package com.demo.healthcheck.health;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

/**
 * Health check #9 — API SOAP sans endpoint de santé dédié.
 *
 * <h2>Scénario</h2>
 * <p>Certaines APIs legacy exposent uniquement des services SOAP.
 * Elles n'ont pas de {@code /health} ni de code HTTP significatif
 * (elles retournent souvent {@code 200} même en cas d'erreur fonctionnelle).
 * Le seul moyen de vérifier qu'elles fonctionnent est d'envoyer une vraie
 * requête et d'analyser le contenu de la réponse XML.</p>
 *
 * <h2>Stratégie</h2>
 * <p>On envoie une requête SOAP connue pour retourner une erreur métier
 * déterministe (ex : recherche sans résultat → code {@code 01}).
 * Si on obtient ce code → le service traite bien les requêtes → {@code UP}.<br>
 * Tout autre code ou exception → {@code DOWN}.</p>
 *
 * <pre>
 * Requête SOAP  ──►  Service  ──►  code "01" (erreur métier attendue)  ──►  UP
 *                               ──►  autre code                         ──►  DOWN
 *                               ──►  exception / timeout                ──►  DOWN
 * </pre>
 *
 * <h2>Sécurité XML — protection XXE</h2>
 * <p>Le parsing XML est configuré pour désactiver les entités externes
 * (XXE — XML External Entity). Sans cette précaution, un attaquant
 * contrôlant la réponse pourrait lire des fichiers locaux via une entité
 * {@code DOCTYPE} malveillante.</p>
 *
 * <h2>Mock embarqué</h2>
 * <p>Un mock SOAP est disponible sur {@code POST /mock/soap} (voir
 * {@code SoapMockController}) pour tester sans dépendance externe.</p>
 *
 * <h2>Résultat attendu</h2>
 * <pre>{@code
 * GET /actuator/health/soapApi
 * {
 *   "status": "UP",
 *   "details": {
 *     "url": "http://localhost:8080/mock/soap",
 *     "soapCode": "01",
 *     "soapLibelle": "Aucun fichier correspondant aux critères de recherche trouvé"
 *   }
 * }
 * }</pre>
 */
@Component
public class SoapApiHealthIndicator implements HealthIndicator {

    /**
     * Requête SOAP envoyée pour tester le service.
     * Conçue pour produire une réponse déterministe (erreur métier attendue).
     */
    private static final String SOAP_REQUEST = """
            <?xml version="1.0" encoding="UTF-8"?>
            <soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/">
                <soap:Body>
                    <pRequete>
                        <criteres>
                            <reference>HEALTH-CHECK-PROBE</reference>
                        </criteres>
                    </pRequete>
                </soap:Body>
            </soap:Envelope>
            """;

    private final RestClient restClient;
    private final String soapUrl;
    private final String expectedCode;

    public SoapApiHealthIndicator(
            RestClient restClient,
            @Value("${app.health.soap-api.url}") String soapUrl,
            @Value("${app.health.soap-api.expected-code}") String expectedCode) {
        this.restClient = restClient;
        this.soapUrl = soapUrl;
        this.expectedCode = expectedCode;
    }

    @Override
    public Health health() {
        try {
            String responseBody = restClient.post()
                    .uri(soapUrl)
                    .contentType(MediaType.TEXT_XML)
                    .body(SOAP_REQUEST)
                    .retrieve()
                    .body(String.class);

            SoapResult result = parseSoapResponse(responseBody);

            if (expectedCode.equals(result.code())) {
                return Health.up()
                        .withDetail("url", soapUrl)
                        .withDetail("soapCode", result.code())
                        .withDetail("soapLibelle", result.libelle())
                        .build();
            }

            return Health.down()
                    .withDetail("url", soapUrl)
                    .withDetail("soapCode", result.code())
                    .withDetail("soapLibelle", result.libelle())
                    .withDetail("expectedCode", expectedCode)
                    .withDetail("reason", "Unexpected SOAP response code")
                    .build();

        } catch (Exception e) {
            return Health.down()
                    .withDetail("url", soapUrl)
                    .withDetail("reason", e.getMessage())
                    .build();
        }
    }

    /**
     * Parse la réponse SOAP et extrait {@code <code>} et {@code <libelle>}
     * depuis {@code <soap:Body> > <pReponse> > <resultat>}.
     *
     * <p>Le {@link DocumentBuilder} est recréé à chaque appel car il n'est pas
     * thread-safe. {@link DocumentBuilderFactory} est thread-safe et réutilisable.</p>
     */
    private SoapResult parseSoapResponse(String xml) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();

        // Protection XXE : désactive les entités externes
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setExpandEntityReferences(false);

        DocumentBuilder builder = factory.newDocumentBuilder();
        Document doc = builder.parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));

        String code    = extractText(doc, "code");
        String libelle = extractText(doc, "libelle");

        return new SoapResult(code, libelle);
    }

    private String extractText(Document doc, String tagName) {
        NodeList nodes = doc.getElementsByTagName(tagName);
        if (nodes.getLength() == 0) {
            return "N/A";
        }
        return nodes.item(0).getTextContent().trim();
    }

    private record SoapResult(String code, String libelle) {}
}
