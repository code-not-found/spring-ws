package com.codenotfound.ws.security;

import org.apache.wss4j.common.WSS4JConstants;
import org.apache.wss4j.common.crypto.Merlin;
import org.springframework.boot.ssl.SslBundle;
import org.springframework.ws.soap.security.wss4j2.Wss4jSecurityInterceptor;

/**
 * Creates the WS-Security interceptor that the client and the server both use.
 */
public final class SignatureInterceptorFactory {

  // the parts of the message to sign: the body and the time stamp
  private static final String SIGNATURE_PARTS =
      "{}{" + WSS4JConstants.URI_SOAP11_ENV + "}Body;{}{" + WSS4JConstants.WSU_NS + "}Timestamp";

  private SignatureInterceptorFactory() {}

  public static Wss4jSecurityInterceptor create(SslBundle sslBundle) {
    // our own private key and certificate, and the certificate of the other side
    Merlin crypto = new Merlin();
    crypto.setKeyStore(sslBundle.getStores().getKeyStore());
    crypto.setTrustStore(sslBundle.getStores().getTrustStore());

    Wss4jSecurityInterceptor interceptor = new Wss4jSecurityInterceptor();
    // add a time stamp to the outgoing message and sign it with our private key
    interceptor.setSecurementActions("Timestamp Signature");
    interceptor.setSecurementUsername(sslBundle.getKey().getAlias());
    interceptor.setSecurementPassword(sslBundle.getStores().getKeyStorePassword());
    interceptor.setSecurementSignatureCrypto(crypto);
    interceptor.setSecurementSignatureParts(SIGNATURE_PARTS);
    // RSA with SHA-256 instead of the SHA-1 defaults of WSS4J
    interceptor.setSecurementSignatureAlgorithm(WSS4JConstants.RSA_SHA256);
    interceptor.setSecurementSignatureDigestAlgorithm(WSS4JConstants.SHA256);
    // check the time stamp and the signature of the incoming message
    interceptor.setValidationActions("Timestamp Signature");
    interceptor.setValidationSignatureCrypto(crypto);
    return interceptor;
  }
}
