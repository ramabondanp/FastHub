package com.fastaccess.helper;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

public class OAuthHelperTest {

    @Test public void codeChallengeMatchesRfc7636Example() {
        assertEquals("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM",
                OAuthHelper.codeChallenge("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"));
    }

    @Test public void randomTokenIsAValidCodeVerifier() {
        String token = OAuthHelper.randomToken();
        assertTrue(token, token.matches("[A-Za-z0-9_-]{43}"));
        assertNotEquals(token, OAuthHelper.randomToken());
    }
}
