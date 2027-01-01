package app.southstar21.extension.chrome.signin;

/** Google's account types, as Chrome knows them and as MicroG does. */
final class AccountTypes {
    static final String CHROMES = "com.google";
    static final String MICROGS = "app.morphe";

    private AccountTypes() {
    }

    /** The type MicroG has for Chrome's {@code type}. Others stay as they are, and MicroG has no accounts of those. */
    static String forMicroG(String type) {
        return CHROMES.equals(type) ? MICROGS : type;
    }

    /** The type Chrome has for MicroG's {@code type}. */
    static String forChrome(String type) {
        return MICROGS.equals(type) ? CHROMES : type;
    }
}
