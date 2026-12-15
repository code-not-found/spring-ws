package com.codenotfound.ws.interceptor;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

import org.springframework.ws.transport.TransportOutputStream;

/**
 * Collects the headers and the content that a {@code WebServiceMessage} writes to a transport.
 */
public class ByteArrayTransportOutputStream extends TransportOutputStream {

  private final ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();

  @Override
  public void addHeader(String name, String value) throws IOException {
    byteArrayOutputStream.write((name + ": " + value + "\n").getBytes(StandardCharsets.UTF_8));
  }

  @Override
  protected OutputStream createOutputStream() {
    return byteArrayOutputStream;
  }

  @Override
  public String toString() {
    return byteArrayOutputStream.toString(StandardCharsets.UTF_8);
  }
}
