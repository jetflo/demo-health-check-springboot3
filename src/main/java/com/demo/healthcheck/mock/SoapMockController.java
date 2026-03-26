package com.demo.healthcheck.mock;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Mock embarqué du service SOAP externe — pour la démo uniquement.
 *
 * <h2>Pourquoi un mock embarqué ?</h2>
 * <p>Le service SOAP réel n'est pas disponible dans l'environnement de démo.
 * Plutôt que d'ajouter un conteneur Docker supplémentaire (WireMock, MockServer),
 * on expose un endpoint sur le même port applicatif ({@code 8080}).
 * Cela suffit pour démontrer le fonctionnement du {@code SoapApiHealthIndicator}.</p>
 *
 * <h2>En production</h2>
 * <p>Ce contrôleur doit être supprimé ou désactivé (profil Spring, feature flag).
 * L'URL dans {@code application.yml} doit pointer vers le vrai service SOAP.</p>
 *
 * <h2>Réponse simulée</h2>
 * <p>Retourne systématiquement un code {@code 01} (erreur métier "aucun résultat"),
 * qui est le code attendu par le health check → statut {@code UP}.</p>
 *
 * <p>Pour simuler un {@code DOWN} : modifier la réponse avec un code différent,
 * par exemple {@code 99} (erreur technique).</p>
 */
@RestController
@RequestMapping("/mock")
public class SoapMockController {

    private static final String SOAP_RESPONSE_UP = """
            <?xml version="1.0" encoding="UTF-8"?>
            <soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/">
                <soap:Header/>
                <soap:Body>
                    <pReponse>
                        <resultat>
                            <code>01</code>
                            <libelle>Aucun fichier correspondant aux critères de recherche trouvé</libelle>
                        </resultat>
                    </pReponse>
                </soap:Body>
            </soap:Envelope>
            """;

    /**
     * Simule le service SOAP externe.
     * Retourne un code "01" → le health check passe UP.
     *
     * <p>Pour tester le cas DOWN : remplacer {@code SOAP_RESPONSE_UP}
     * par une réponse avec un code différent de "01".</p>
     */
    @PostMapping(
            path = "/soap",
            consumes = MediaType.TEXT_XML_VALUE,
            produces = MediaType.TEXT_XML_VALUE
    )
    public String handleSoapRequest() {
        return SOAP_RESPONSE_UP;
    }
}
