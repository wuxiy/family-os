package com.familyos.auth.oidc;

import com.nimbusds.oauth2.sdk.http.HTTPRequest;
import com.nimbusds.oauth2.sdk.http.HTTPResponse;
import java.io.IOException;

@FunctionalInterface
interface OidcTransport {
  HTTPResponse send(HTTPRequest request) throws IOException;
}
