package com.hospital.admin.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509ExtendedTrustManager;
import javax.net.ssl.X509TrustManager;
import java.io.IOException;
import java.net.http.HttpClient;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.util.HexFormat;

@Configuration
public class KeycloakHttpClientConfiguration {

    private static final String CERTIFICATE_LOCATION = "classpath:certificates/keycloak-server.crt";
    private static final String EXPECTED_CERTIFICATE_SHA256 =
            "9E:AE:14:27:09:DE:C3:70:87:EE:A8:09:AF:13:E3:B2:60:A4:AA:03:20:F4:06:E5:1C:AC:74:4F:66:DE:47:7D";

    @Bean
    public RestClient keycloakRestClient(
            @Value("${keycloak.ssl.use-uat-certificate:false}") boolean useUatCertificate,
            Environment environment,
            ResourceLoader resourceLoader) throws GeneralSecurityException, IOException {
        if (useUatCertificate && (!environment.acceptsProfiles(Profiles.of("local"))
                || environment.acceptsProfiles(Profiles.of("prod", "production")))) {
            throw new IllegalStateException("UAT Keycloak certificate trust can only be enabled in the local profile");
        }

        Resource certificate = resourceLoader.getResource(CERTIFICATE_LOCATION);
        return createRestClient(useUatCertificate, certificate);
    }

    static RestClient createRestClient(boolean useUatCertificate, Resource certificate)
            throws GeneralSecurityException, IOException {
        HttpClient.Builder httpClientBuilder = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10));
        if (useUatCertificate) {
            httpClientBuilder.sslContext(createSslContext(certificate));
        }

        return RestClient.builder()
                .requestFactory(new JdkClientHttpRequestFactory(httpClientBuilder.build()))
                .build();
    }

    static SSLContext createSslContext(Resource certificateResource)
            throws GeneralSecurityException, IOException {
        SSLContext sslContext = SSLContext.getInstance("TLS");
        sslContext.init(null, new TrustManager[]{createUatTrustManager(certificateResource)}, new SecureRandom());
        return sslContext;
    }

    static X509ExtendedTrustManager createUatTrustManager(Resource certificateResource)
            throws GeneralSecurityException, IOException {
        X509Certificate uatCertificate = loadUatCertificate(certificateResource);

        KeyStore additionalTrustStore = KeyStore.getInstance(KeyStore.getDefaultType());
        additionalTrustStore.load(null, null);
        additionalTrustStore.setCertificateEntry("uat-keycloak", uatCertificate);

        TrustManagerFactory additionalTrustManagerFactory =
                TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        additionalTrustManagerFactory.init(additionalTrustStore);

        TrustManagerFactory defaultTrustManagerFactory =
                TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        defaultTrustManagerFactory.init((KeyStore) null);

        X509TrustManager defaultTrustManager = findX509TrustManager(defaultTrustManagerFactory.getTrustManagers());
        X509TrustManager additionalTrustManager = findX509TrustManager(additionalTrustManagerFactory.getTrustManagers());

        return CompositeX509ExtendedTrustManager.combine(defaultTrustManager, additionalTrustManager);
    }

    static X509Certificate loadUatCertificate(Resource certificateResource)
            throws GeneralSecurityException, IOException {
        CertificateFactory certificateFactory = CertificateFactory.getInstance("X.509");
        X509Certificate certificate;
        try (var inputStream = certificateResource.getInputStream()) {
            certificate = (X509Certificate) certificateFactory.generateCertificate(inputStream);
        }

        certificate.checkValidity();
        String actualFingerprint = HexFormat.ofDelimiter(":").withUpperCase()
                .formatHex(MessageDigest.getInstance("SHA-256").digest(certificate.getEncoded()));
        if (!EXPECTED_CERTIFICATE_SHA256.equals(actualFingerprint)) {
            throw new CertificateException("UAT Keycloak certificate SHA-256 fingerprint does not match the pinned certificate");
        }
        return certificate;
    }

    private static X509TrustManager findX509TrustManager(TrustManager[] trustManagers)
            throws GeneralSecurityException {
        for (TrustManager trustManager : trustManagers) {
            if (trustManager instanceof X509TrustManager x509TrustManager) {
                return x509TrustManager;
            }
        }
        throw new GeneralSecurityException("No X509TrustManager available from the trust manager factory");
    }
}