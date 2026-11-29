package com.hospital.admin.config;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import javax.net.ssl.SSLSession;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.SSLEngineResult;
import javax.net.ssl.X509ExtendedTrustManager;
import java.net.Socket;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KeycloakHttpClientConfigurationTest {

    private final X509Certificate certificate = KeycloakHttpClientConfiguration
            .loadUatCertificate(new ClassPathResource("certificates/keycloak-server.crt"));

    KeycloakHttpClientConfigurationTest() throws Exception {
    }

    @Test
    void loadsPinnedUatCertificateAndCreatesTrustContext() throws Exception {
        assertTrue(certificate.getSubjectX500Principal().getName().contains("CN=20.193.140.173"));
        assertDoesNotThrow(() -> KeycloakHttpClientConfiguration.createSslContext(
                new ClassPathResource("certificates/keycloak-server.crt")));
    }

    @Test
    void trustsTheUatCertificateAsAnAdditionalAnchor() throws Exception {
        X509ExtendedTrustManager trustManager = trustManagerForUatCertificate();

        assertDoesNotThrow(() -> trustManager.checkServerTrusted(new X509Certificate[]{certificate}, "RSA"));
    }

    @Test
    void preservesSuccessfulDefaultTrustAndUsesSocketAndEngineOverloads() throws Exception {
        RecordingTrustManager defaults = new RecordingTrustManager(true);
        RecordingTrustManager additional = new RecordingTrustManager(false);
        X509ExtendedTrustManager trustManager = CompositeX509ExtendedTrustManager.combine(defaults, additional);
        Socket socket = new Socket();
        SSLEngine engine = new SSLEngine() {
            @Override public void beginHandshake() { }
            @Override public void closeInbound() { }
            @Override public void closeOutbound() { }
            @Override public Runnable getDelegatedTask() { return null; }
            @Override public String[] getEnabledCipherSuites() { return new String[0]; }
            @Override public String[] getEnabledProtocols() { return new String[0]; }
            @Override public boolean getEnableSessionCreation() { return false; }
            @Override public SSLEngineResult.HandshakeStatus getHandshakeStatus() { return null; }
            @Override public boolean getNeedClientAuth() { return false; }
            @Override public SSLSession getSession() { return null; }
            @Override public String[] getSupportedCipherSuites() { return new String[0]; }
            @Override public String[] getSupportedProtocols() { return new String[0]; }
            @Override public boolean getUseClientMode() { return false; }
            @Override public boolean getWantClientAuth() { return false; }
            @Override public boolean isInboundDone() { return false; }
            @Override public boolean isOutboundDone() { return false; }
            @Override public void setEnabledCipherSuites(String[] suites) { }
            @Override public void setEnabledProtocols(String[] protocols) { }
            @Override public void setEnableSessionCreation(boolean flag) { }
            @Override public void setNeedClientAuth(boolean need) { }
            @Override public void setUseClientMode(boolean mode) { }
            @Override public void setWantClientAuth(boolean want) { }
            @Override public SSLEngineResult unwrap(java.nio.ByteBuffer src, java.nio.ByteBuffer[] dsts,
                                                    int offset, int length) { return null; }
            @Override public SSLEngineResult wrap(java.nio.ByteBuffer[] srcs, int offset, int length,
                                                  java.nio.ByteBuffer dst) { return null; }
        };

        trustManager.checkServerTrusted(new X509Certificate[]{certificate}, "RSA", socket);
        trustManager.checkServerTrusted(new X509Certificate[]{certificate}, "RSA", engine);

        assertEquals(List.of("server-socket", "server-engine"), defaults.calls);
        assertTrue(additional.calls.isEmpty());
    }

    @Test
    void fallsBackToAdditionalManagerForEngineAndClientTrustUsesOnlyDefaults() throws Exception {
        RecordingTrustManager defaults = new RecordingTrustManager(false);
        RecordingTrustManager additional = new RecordingTrustManager(true);
        X509ExtendedTrustManager trustManager = CompositeX509ExtendedTrustManager.combine(defaults, additional);
        Socket socket = new Socket();
        SSLEngine engine = new SSLEngine() {
            @Override public void beginHandshake() { }
            @Override public void closeInbound() { }
            @Override public void closeOutbound() { }
            @Override public Runnable getDelegatedTask() { return null; }
            @Override public String[] getEnabledCipherSuites() { return new String[0]; }
            @Override public String[] getEnabledProtocols() { return new String[0]; }
            @Override public boolean getEnableSessionCreation() { return false; }
            @Override public SSLEngineResult.HandshakeStatus getHandshakeStatus() { return null; }
            @Override public boolean getNeedClientAuth() { return false; }
            @Override public SSLSession getSession() { return null; }
            @Override public String[] getSupportedCipherSuites() { return new String[0]; }
            @Override public String[] getSupportedProtocols() { return new String[0]; }
            @Override public boolean getUseClientMode() { return false; }
            @Override public boolean getWantClientAuth() { return false; }
            @Override public boolean isInboundDone() { return false; }
            @Override public boolean isOutboundDone() { return false; }
            @Override public void setEnabledCipherSuites(String[] suites) { }
            @Override public void setEnabledProtocols(String[] protocols) { }
            @Override public void setEnableSessionCreation(boolean flag) { }
            @Override public void setNeedClientAuth(boolean need) { }
            @Override public void setUseClientMode(boolean mode) { }
            @Override public void setWantClientAuth(boolean want) { }
            @Override public SSLEngineResult unwrap(java.nio.ByteBuffer src, java.nio.ByteBuffer[] dsts,
                                                    int offset, int length) { return null; }
            @Override public SSLEngineResult wrap(java.nio.ByteBuffer[] srcs, int offset, int length,
                                                  java.nio.ByteBuffer dst) { return null; }
        };

        trustManager.checkServerTrusted(new X509Certificate[]{certificate}, "RSA", engine);
        trustManager.checkClientTrusted(new X509Certificate[]{certificate}, "RSA");
        trustManager.checkClientTrusted(new X509Certificate[]{certificate}, "RSA", socket);
        trustManager.checkClientTrusted(new X509Certificate[]{certificate}, "RSA", engine);

        assertEquals(List.of("server-engine", "client", "client-socket", "client-engine"), defaults.calls);
        assertEquals(List.of("server-engine"), additional.calls);
    }

    @Test
    void rejectsServerCertificateWhenBothManagersRejectIt() {
        RecordingTrustManager defaults = new RecordingTrustManager(false);
        RecordingTrustManager additional = new RecordingTrustManager(false);
        X509ExtendedTrustManager trustManager = CompositeX509ExtendedTrustManager.combine(defaults, additional);

        assertThrows(CertificateException.class,
                () -> trustManager.checkServerTrusted(new X509Certificate[]{certificate}, "RSA"));
        assertEquals(List.of("server"), defaults.calls);
        assertEquals(List.of("server"), additional.calls);
    }

    private X509ExtendedTrustManager trustManagerForUatCertificate() throws Exception {
        return KeycloakHttpClientConfiguration.createUatTrustManager(
                new ClassPathResource("certificates/keycloak-server.crt"));
    }

    private static final class RecordingTrustManager extends X509ExtendedTrustManager {
        private final boolean acceptServer;
        private final List<String> calls = new ArrayList<>();

        private RecordingTrustManager(boolean acceptServer) {
            this.acceptServer = acceptServer;
        }

        @Override public void checkClientTrusted(X509Certificate[] chain, String authType) { calls.add("client"); }
        @Override public void checkClientTrusted(X509Certificate[] chain, String authType, Socket socket) { calls.add("client-socket"); }
        @Override public void checkClientTrusted(X509Certificate[] chain, String authType, SSLEngine engine) { calls.add("client-engine"); }
        @Override public void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException {
            calls.add("server");
            rejectWhenConfigured();
        }
        @Override public void checkServerTrusted(X509Certificate[] chain, String authType, Socket socket) throws CertificateException {
            calls.add("server-socket");
            rejectWhenConfigured();
        }
        @Override public void checkServerTrusted(X509Certificate[] chain, String authType, SSLEngine engine) throws CertificateException {
            calls.add("server-engine");
            rejectWhenConfigured();
        }
        @Override public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }

        private void rejectWhenConfigured() throws CertificateException {
            if (!acceptServer) {
                throw new CertificateException("Rejected by test trust manager");
            }
        }
    }
}