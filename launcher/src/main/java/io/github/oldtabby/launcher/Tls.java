package io.github.oldtabby.launcher;

import android.content.Context;

import java.io.IOException;
import java.io.InputStream;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;

/**
 * Android 5 stopped receiving certificate updates years ago, so it rejects many healthy websites.
 * This checks a site against the system's list first and then against four current public roots
 * shipped in res/raw/extra_roots.pem. Nothing is ever accepted unchecked.
 */
final class Tls {
    private static SSLSocketFactory factory;

    private Tls() {}

    static synchronized SSLSocketFactory factory(Context c) throws IOException {
        if (factory != null) return factory;
        try (InputStream in = c.getResources().openRawResource(R.raw.extra_roots)) {
            KeyStore extra = KeyStore.getInstance(KeyStore.getDefaultType());
            extra.load(null, null);
            int n = 0;
            for (Certificate cert : CertificateFactory.getInstance("X.509").generateCertificates(in)) {
                extra.setCertificateEntry("root" + n++, cert);
            }
            if (n == 0) throw new IOException("The bundled roots could not be read");
            X509TrustManager system = manager(null), bundled = manager(extra);
            SSLContext ctx = SSLContext.getInstance("TLS");
            ctx.init(null, new TrustManager[]{new Either(system, bundled)}, null);
            return factory = ctx.getSocketFactory();
        } catch (GeneralSecurityException e) {
            throw new IOException(e);
        }
    }

    private static X509TrustManager manager(KeyStore store) throws GeneralSecurityException {
        TrustManagerFactory f = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        f.init(store);
        for (TrustManager t : f.getTrustManagers()) if (t instanceof X509TrustManager) return (X509TrustManager) t;
        throw new GeneralSecurityException("No X.509 trust manager");
    }

    private static final class Either implements X509TrustManager {
        private final X509TrustManager a, b;
        Either(X509TrustManager a, X509TrustManager b) { this.a = a; this.b = b; }

        @Override public void checkServerTrusted(X509Certificate[] chain, String type) throws CertificateException {
            try { a.checkServerTrusted(chain, type); }
            catch (CertificateException tooOld) { b.checkServerTrusted(chain, type); }
        }

        @Override public void checkClientTrusted(X509Certificate[] chain, String type) throws CertificateException {
            a.checkClientTrusted(chain, type);
        }

        @Override public X509Certificate[] getAcceptedIssuers() {
            X509Certificate[] x = a.getAcceptedIssuers(), y = b.getAcceptedIssuers();
            X509Certificate[] all = java.util.Arrays.copyOf(x, x.length + y.length);
            System.arraycopy(y, 0, all, x.length, y.length);
            return all;
        }
    }
}
