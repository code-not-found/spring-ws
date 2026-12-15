package com.codenotfound.ws.interceptor;

import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ws.WebServiceMessage;

public final class HttpLoggingUtils {

  private static final Logger LOGGER = LoggerFactory.getLogger(HttpLoggingUtils.class);

  private HttpLoggingUtils() {}

  public static void logMessage(String id, WebServiceMessage webServiceMessage) {
    try {
      // writeTo() also writes the headers, because the stream is a TransportOutputStream
      ByteArrayTransportOutputStream outputStream = new ByteArrayTransportOutputStream();
      webServiceMessage.writeTo(outputStream);

      LOGGER.info("{}\n{}", id, outputStream);
    } catch (IOException e) {
      LOGGER.error("Unable to log HTTP message.", e);
    }
  }
}
