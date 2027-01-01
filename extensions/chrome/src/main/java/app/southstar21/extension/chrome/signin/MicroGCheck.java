package app.southstar21.extension.chrome.signin;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;

/** Whether the installed MicroG is the one accounts may be asked of: Morphe's own, known by its certificate. */
final class MicroGCheck {
    /** What stands under MicroG's package name on this phone. */
    enum State {
        /** Morphe's MicroG, switched on. */
        OURS,
        MISSING,
        TURNED_OFF,
        /** An app of that name with another certificate, or with more than one. */
        ANOTHER
    }

    /** SHA-256 of the certificate Morphe signs MicroG with. */
    static final String CERTIFICATE = "0b6c9515afb195fac59601696ba0a7907a0b217ccf720b43148427ccf64343e7";

    private MicroGCheck() {
    }

    /**
     * What an app installed under MicroG's name is, by the certificates it is signed with now.
     *
     * @param certificates each signer's certificate in full, or null when they couldn't be read
     */
    static State state(boolean installed, boolean enabled, byte[][] certificates) {
        if (!installed) return State.MISSING;
        if (!isMorphes(certificates)) return State.ANOTHER;
        return enabled ? State.OURS : State.TURNED_OFF;
    }

    /** Whether there is one signer and its certificate is Morphe's. */
    static boolean isMorphes(byte[][] certificates) {
        return certificates != null && certificates.length == 1 && certificates[0] != null
                && Arrays.equals(sha256(certificates[0]), bytes(CERTIFICATE));
    }

    private static byte[] sha256(byte[] data) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(data);
        } catch (NoSuchAlgorithmException e) {
            // Every Android has it. Without it nothing can be compared, so nothing is accepted.
            return null;
        }
    }

    private static byte[] bytes(String hex) {
        byte[] out = new byte[hex.length() / 2];
        for (int i = 0; i < out.length; i++) out[i] = (byte) Integer.parseInt(hex.substring(2 * i, 2 * i + 2), 16);
        return out;
    }
}
