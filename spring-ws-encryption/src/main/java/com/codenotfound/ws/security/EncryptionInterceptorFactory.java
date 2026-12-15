package com.codenotfound.ws.security;

import org.apache.wss4j.common.WSS4JConstants;
import org.apache.wss4j.common.crypto.Merlin;
import org.springframework.boot.ssl.SslBundle;
import org.springframework.ws.soap.security.wss4j2.Wss4jSecurityInterceptor;
import org.springframework.ws.soap.security.wss4j2.callback.KeyStoreCallbackHandler;

/**
 * Creates the WS-Security interceptor that the client and the server both use.
 */
public final class EncryptionInterceptorFactory {

  private EncryptionInterceptorFactory() {}

  /**
   * @param sslBundle our own private key, and the certificate of the other side
   * @param encryptionUser the alias of the certificate of the other side
   * @param encryptionParts the parts of the outgoing message to encrypt
   */
  public static Wss4jSecurityInterceptor create(SslBundle sslBundle, String encryptionUser,
      String encryptionParts) {
    Merlin crypto = new Merlin();
    crypto.setKeyStore(sslBundle.getStores().getKeyStore());
    crypto.setTrustStore(sslBundle.getStores().getTrustStore());

    Wss4jSecurityInterceptor interceptor = new Wss4jSecurityInterceptor();
    // encrypt the outgoing message with the public key of the other side
    interceptor.setSecurementActions("Encrypt");
    interceptor.setSecurementEncryptionUser(encryptionUser);
    interceptor.setSecurementEncryptionCrypto(crypto);
    interceptor.setSecurementEncryptionParts(encryptionParts);
    // AES-256 in GCM mode instead of the AES-128 in CBC mode default of WSS4J
    interceptor.setSecurementEncryptionSymAlgorithm(WSS4JConstants.AES_256_GCM);
    // decrypt the incoming message with our own private key
    interceptor.setValidationActions("Encrypt");
    interceptor.setValidationDecryptionCrypto(crypto);
    // gives WSS4J the password of our private key
    KeyStoreCallbackHandler callbackHandler = new KeyStoreCallbackHandler();
    callbackHandler.setPrivateKeyPassword(sslBundle.getStores().getKeyStorePassword());
    interceptor.setValidationCallbackHandler(callbackHandler);
    return interceptor;
  }
}
