package app.southstar21.extension.chrome.signin;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import app.southstar21.extension.chrome.signin.MicroGCheck.State;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.security.MessageDigest;
import java.security.cert.CertificateFactory;
import java.util.Arrays;
import java.util.Base64;

public class MicroGCheckTest {
    /** The certificate itself, from Morphe's MicroG 8.0.1. It's public: every copy of the app has it. */
    private static final byte[] MORPHES = Base64.getDecoder().decode("MIIDcDCCAligAwIBAgIEBzByAjANBgkqhkiG9w0BAQsFADBRMQkwBwYDVQQGEwAxCTAHBgNVBAgTADEJMAcGA1UEBxMAMRIwEAYDVQQKEwlNb3JwaGVBcHAxCTAHBgNVBAsTADEPMA0GA1UEAxMGTW9ycGhlMCAXDTI1MTEyNzEwNDY1MloYDzIxMjQxMTAzMTA0NjUyWjBRMQkwBwYDVQQGEwAxCTAHBgNVBAgTADEJMAcGA1UEBxMAMRIwEAYDVQQKEwlNb3JwaGVBcHAxCTAHBgNVBAsTADEPMA0GA1UEAxMGTW9ycGhlMIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEA86jzijJ0vNBW5k40GWnEqa8KzPY9rdwWGOZKilWLlM7/kMAu1/p7Y+h1EKiIqukfoKwXiVPCPrw51CYSn2cE6h4QVUVMOp4YyiytSEBDeSaPw4JHfL4AgZdaoaC1HS9SgyxM6RWiTsTjdKJp+NmyXFt7kRbquyCCHDsq6xGM+lLkWN6KpNztZ+Xg7Tlh++op1W9j9psTs4lEqUYKB8sF7ku926inxrlZZdNmORMTJtiO4bHisIjIV3OYGk8E8AnFuO0ndljptpIqO1KcUD34PcHrr/Uf8O8HN4TwhPIqZ7HJa4QHlHHDszJey0ALkcNIBWOlBTkgaKpsEIc505ozNQIDAQABo04wTDArBgNVHRAEJDAigA8yMDI1MTEyNzEwNDY1MlqBDzIxMjQxMTAzMTA0NjUyWjAdBgNVHQ4EFgQUtyYqA4axt3hxZkFb08Ndc7ryzR8wDQYJKoZIhvcNAQELBQADggEBAMZR2VPTMQ7xBm3gzPmTbI8TAp/1pOUY9Ce3wGHafGJnhoP3XA0Cd1EMPelfHuW2FA4/G4iJJ0FOh2ncV92B3LDD92BZ+2xCXGq2pMnRHDFCMyFXrwvimttjkWar7lX1/FvdjNaJ+YwzNnZHi671groW6hJbuibmi903D9S93bECJwo/J9ewEOFZs5GgbgU11UyFoutZ25CpsqOzzFPmLfVHmncwCOyk03BXQQyb92iyU3JZ+3fIcVfQyAx9cQN3+EyAUQR81bcO/BjWzeMJPj3k8kus9pLUDKszdbCKmmzN3wM+VkEl8w/Ti3iG9N7U+9vDVOiwVXGtxPMyr3wvChQ=");
    private static final byte[] ANOTHERS = {1, 2, 3};

    private static State installed(byte[]... certificates) {
        return MicroGCheck.state(true, true, certificates);
    }

    @Test
    public void theRealCertificateIsAccepted() throws Exception {
        assertEquals(State.OURS, installed(MORPHES));
        // And it is a whole certificate, with the fingerprint that is written down.
        byte[] read = CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(MORPHES)).getEncoded();
        assertArrayEquals(MORPHES, read);
        StringBuilder hex = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(read)) hex.append(String.format("%02x", b));
        assertEquals(MicroGCheck.CERTIFICATE, hex.toString());
    }

    @Test
    public void theNameAloneIsNotEnough() {
        assertEquals(State.ANOTHER, installed(ANOTHERS));
        assertEquals(State.ANOTHER, installed());
        assertEquals(State.ANOTHER, installed((byte[]) null));
        assertEquals(State.ANOTHER, installed(new byte[0]));
        assertEquals(State.ANOTHER, MicroGCheck.state(true, true, null));
    }

    @Test
    public void oneByteOffIsAnother() {
        byte[] changed = MORPHES.clone();
        changed[changed.length / 2] ^= 1;
        assertEquals(State.ANOTHER, installed(changed));
        assertEquals(State.ANOTHER, installed(Arrays.copyOf(MORPHES, MORPHES.length - 1)));
    }

    @Test
    public void aSecondSignerIsAnother() {
        assertEquals(State.ANOTHER, installed(MORPHES, ANOTHERS));
        assertEquals(State.ANOTHER, installed(ANOTHERS, MORPHES));
        assertEquals(State.ANOTHER, installed(MORPHES, MORPHES));
    }

    @Test
    public void notThereAndTurnedOff() {
        assertEquals(State.MISSING, MicroGCheck.state(false, false, null));
        assertEquals(State.TURNED_OFF, MicroGCheck.state(true, false, new byte[][]{MORPHES}));
        // Turning a wrong one on wouldn't help.
        assertEquals(State.ANOTHER, MicroGCheck.state(true, false, new byte[][]{ANOTHERS}));
    }

    @Test
    public void isMorphes() {
        assertTrue(MicroGCheck.isMorphes(new byte[][]{MORPHES}));
        assertFalse(MicroGCheck.isMorphes(null));
    }
}
