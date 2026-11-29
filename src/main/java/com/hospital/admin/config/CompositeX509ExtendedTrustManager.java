package com.hospital.admin.config;

import javax.net.ssl.SSLEngine;
import javax.net.ssl.X509ExtendedTrustManager;
import javax.net.ssl.X509TrustManager;
import java.net.Socket;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

final class CompositeX509ExtendedTrustManager extends X509ExtendedTrustManager {

    private final X509ExtendedTrustManager defaultTrustManager;
    private final X509ExtendedTrustManager additionalTrustManager;

    private CompositeX509ExtendedTrustManager(
            X509TrustManager defaultTrustManager,
            X509TrustManager additionalTrustManager) {
        this.defaultTrustManager = asExtended(defaultTrustManager);
        this.additionalTrustManager = asExtended(additionalTrustManager);
    }

    static X509ExtendedTrustManager combine(
            X509TrustManager defaultTrustManager,
            X509TrustManager additionalTrustManager) {
        return new CompositeX509ExtendedTrustManager(defaultTrustManager, additionalTrustManager);
    }

    @Override
    public void checkClientTrusted(X509Certificate[] chain, String authType) throws CertificateException {
        defaultTrustManager.checkClientTrusted(chain, authType);
    }

    @Override
    public void checkClientTrusted(X509Certificate[] chain, String authType, Socket socket)
            throws CertificateException {
        defaultTrustManager.checkClientTrusted(chain, authType, socket);
    }

    @Override
    public void checkClientTrusted(X509Certificate[] chain, String authType, SSLEngine engine)
            throws CertificateException {
        defaultTrustManager.checkClientTrusted(chain, authType, engine);
    }

    @Override
    public void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException {
        checkServerTrusted(
                () -> defaultTrustManager.checkServerTrusted(chain, authType),
                () -> additionalTrustManager.checkServerTrusted(chain, authType));
    }

    @Override
    public void checkServerTrusted(X509Certificate[] chain, String authType, Socket socket)
            throws CertificateException {
        checkServerTrusted(
                () -> defaultTrustManager.checkServerTrusted(chain, authType, socket),
                () -> additionalTrustManager.checkServerTrusted(chain, authType, socket));
    }

    @Override
    public void checkServerTrusted(X509Certificate[] chain, String authType, SSLEngine engine)
            throws CertificateException {
        checkServerTrusted(
                () -> defaultTrustManager.checkServerTrusted(chain, authType, engine),
                () -> additionalTrustManager.checkServerTrusted(chain, authType, engine));
    }

    @Override
    public X509Certificate[] getAcceptedIssuers() {
        Set<X509Certificate> issuers = new LinkedHashSet<>();
        issuers.addAll(Arrays.asList(defaultTrustManager.getAcceptedIssuers()));
        issuers.addAll(Arrays.asList(additionalTrustManager.getAcceptedIssuers()));
        return issuers.toArray(X509Certificate[]::new);
    }

    private static void checkServerTrusted(TrustCheck defaultCheck, TrustCheck additionalCheck)
            throws CertificateException {
        try {
            defaultCheck.check();
        } catch (CertificateException defaultFailure) {
            try {
                additionalCheck.check();
            } catch (CertificateException additionalFailure) {
                additionalFailure.addSuppressed(defaultFailure);
                throw additionalFailure;
            }
        }
    }

    private static X509ExtendedTrustManager asExtended(X509TrustManager trustManager) {
        if (trustManager instanceof X509ExtendedTrustManager extendedTrustManager) {
            return extendedTrustManager;
        }
        return new X509ExtendedTrustManager() {
            @Override
            public void checkClientTrusted(X509Certificate[] chain, String authType) throws CertificateException {
                trustManager.checkClientTrusted(chain, authType);
            }

            @Override
            public void checkClientTrusted(X509Certificate[] chain, String authType, Socket socket)
                    throws CertificateException {
                trustManager.checkClientTrusted(chain, authType);
            }

            @Override
            public void checkClientTrusted(X509Certificate[] chain, String authType, SSLEngine engine)
                    throws CertificateException {
                trustManager.checkClientTrusted(chain, authType);
            }

            @Override
            public void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException {
                trustManager.checkServerTrusted(chain, authType);
            }

            @Override
            public void checkServerTrusted(X509Certificate[] chain, String authType, Socket socket)
                    throws CertificateException {
                trustManager.checkServerTrusted(chain, authType);
            }

            @Override
            public void checkServerTrusted(X509Certificate[] chain, String authType, SSLEngine engine)
                    throws CertificateException {
                trustManager.checkServerTrusted(chain, authType);
            }

            @Override
            public X509Certificate[] getAcceptedIssuers() {
                return trustManager.getAcceptedIssuers();
            }
        };
    }

    @FunctionalInterface
    private interface TrustCheck {
        void check() throws CertificateException;
    }
}