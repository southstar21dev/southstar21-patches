package app.southstar21.extension.chrome.signin;

import android.accounts.Account;
import android.accounts.AccountManager;
import android.accounts.AccountManagerCallback;
import android.accounts.AccountManagerFuture;
import android.accounts.AuthenticatorException;
import android.app.Activity;
import android.content.ContentProviderClient;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ProviderInfo;
import android.content.pm.Signature;
import android.content.pm.SigningInfo;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Parcelable;
import android.os.RemoteException;
import android.util.Log;
import android.widget.Toast;

import java.util.concurrent.TimeUnit;

import app.southstar21.extension.chrome.ChromeHooks;
import app.southstar21.extension.chrome.bar.ChromeApp;
import app.southstar21.extension.shared.menu.MenuLanguage;
import app.southstar21.extension.shared.settings.Tr;

/**
 * Google accounts from Morphe's MicroG. The patch calls this from the one class of Chrome's that lists
 * accounts and gets their tokens, and where Chrome adds an account. Nothing else in Chrome comes here:
 * all its other questions to Google Play services go where they always went, with Chrome's own check.
 */
@SuppressWarnings("unused")
public final class MicroGSignIn {
    private static final String MICROG = "app.morphe.android.gms";
    private static final String ACCOUNTS = "app.morphe.android.gms.auth.accounts";

    private static volatile Context app;
    /** While Chrome hears that no account can be added, on the main thread. */
    private static boolean refusing;

    private MicroGSignIn() {
    }

    /**
     * In place of Chrome's check of Google Play services, before each list of accounts and each token. As that
     * one does, it throws when the app that would be asked isn't the right one.
     */
    public static void check(Context context) {
        if (app == null) {
            Context whole = context.getApplicationContext();
            app = whole != null ? whole : context;
        }
        MicroGCheck.State state = state(context);
        if (state == MicroGCheck.State.OURS) return;
        Log.w(ChromeHooks.TAG, "No Google accounts: MicroG is " + state);
        refuse();
    }

    /** Throws Chrome's own exception for missing Google Play services. The patch fills it in. */
    private static void refuse() {
        throw new IllegalStateException("MicroG");
    }

    /** Never throws: whatever can't be read isn't accepted. */
    static MicroGCheck.State state(Context context) {
        try {
            PackageInfo info = context.getPackageManager().getPackageInfo(MICROG, PackageManager.GET_SIGNING_CERTIFICATES);
            return MicroGCheck.state(true, info.applicationInfo != null && info.applicationInfo.enabled,
                    certificates(info.signingInfo));
        } catch (PackageManager.NameNotFoundException e) {
            return MicroGCheck.State.MISSING;
        } catch (Throwable t) {
            Log.e(ChromeHooks.TAG, "MicroG can't be checked", t);
            return MicroGCheck.State.ANOTHER;
        }
    }

    private static byte[][] certificates(SigningInfo signing) {
        Signature[] signers = signing != null ? signing.getApkContentsSigners() : null;
        if (signers == null) return null;
        byte[][] out = new byte[signers.length][];
        for (int i = 0; i < out.length; i++) out[i] = signers[i].toByteArray();
        return out;
    }

    /** Chrome's question for the accounts, put to MicroG. The answer has them as Chrome knows them. */
    public static Bundle accounts(ContentProviderClient client, String method, String type, Bundle extras) throws RemoteException {
        // The client was opened by the name of what it offers, which says nothing about who offers it.
        ProviderInfo provider = app != null ? app.getPackageManager().resolveContentProvider(ACCOUNTS, 0) : null;
        if (provider == null || !MICROG.equals(provider.packageName)) throw new RemoteException("Not MicroG's accounts"); // i18n: skip
        Bundle answer = client.call(method, AccountTypes.forMicroG(type), extras);
        if (answer == null) return null;
        Parcelable[] accounts = answer.getParcelableArray("accounts");
        if (accounts == null) return answer;
        for (int i = 0; i < accounts.length; i++) {
            Account account = (Account) accounts[i];
            accounts[i] = new Account(account.name, AccountTypes.forChrome(account.type));
        }
        answer.putParcelableArray("accounts", accounts);
        return answer;
    }

    /** Chrome's {@code account} as MicroG knows it. */
    public static Account forMicroG(Account account) {
        return account == null ? null : new Account(account.name, AccountTypes.forMicroG(account.type));
    }

    /** Chrome asks Android for the way to add an account: MicroG's, or none and a word on why. */
    public static AccountManagerFuture<Bundle> addAccount(AccountManager manager, String type, String tokenType,
            String[] features, Bundle options, Activity activity, AccountManagerCallback<Bundle> callback, Handler handler) {
        MicroGCheck.State state = app != null ? state(app) : MicroGCheck.State.MISSING;
        if (state == MicroGCheck.State.OURS) {
            return manager.addAccount(AccountTypes.forMicroG(type), tokenType, features, options, activity, callback, handler);
        }
        Refused refused = new Refused();
        // Later, as Android would: Chrome isn't done asking yet.
        new Handler(Looper.getMainLooper()).post(() -> {
            say(state);
            refusing = true;
            try {
                if (callback != null) callback.run(refused);
            } finally {
                refusing = false;
            }
        });
        return refused;
    }

    /** Whether Chrome is about to open Android's list of accounts because none can be added. Our message has said why. */
    public static boolean saidWhy() {
        return refusing;
    }

    private static void say(MicroGCheck.State state) {
        if (app == null) return;
        try {
            MenuLanguage.apply(ChromeApp.MENU, app);
            Toast.makeText(app, Tr.t(message(state)), Toast.LENGTH_LONG).show();
        } catch (Throwable t) {
            Log.e(ChromeHooks.TAG, "Message about MicroG failed", t);
        }
    }

    /** Android cuts these off after two lines. */
    static String message(MicroGCheck.State state) {
        switch (state) {
            case TURNED_OFF:
                return "To sign in, turn on MicroG in Android's settings.";
            case ANOTHER:
                return "To sign in, you need Morphe's MicroG. The one installed isn't from Morphe.";
            default:
                return "To sign in, install Morphe's MicroG first.";
        }
    }

    /** The answer when no account can be added, which Chrome takes as one that went wrong. */
    static final class Refused implements AccountManagerFuture<Bundle> {
        @Override
        public boolean cancel(boolean mayInterruptIfRunning) {
            return false;
        }

        @Override
        public boolean isCancelled() {
            return false;
        }

        @Override
        public boolean isDone() {
            return true;
        }

        @Override
        public Bundle getResult() throws AuthenticatorException {
            throw new AuthenticatorException("No MicroG to add an account to"); // i18n: skip
        }

        @Override
        public Bundle getResult(long timeout, TimeUnit unit) throws AuthenticatorException {
            return getResult();
        }
    }
}
