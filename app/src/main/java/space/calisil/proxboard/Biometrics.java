package space.calisil.proxboard;

import android.app.Activity;
import android.hardware.biometrics.BiometricPrompt;
import android.hardware.fingerprint.FingerprintManager;
import android.os.*;
import java.util.function.Consumer;
import javax.crypto.Mac;
import static space.calisil.proxboard.Lang.s;

/** Keep API 28/29 symbols off the Android 8 code path. */
@SuppressWarnings("deprecation")
final class Biometrics {
    static boolean ready(Activity a) {
        try {
            if(Build.VERSION.SDK_INT>=29) return Modern.available(a);
            FingerprintManager fp=a.getSystemService(FingerprintManager.class);
            if(fp!=null && fp.isHardwareDetected() && fp.hasEnrolledFingerprints()) return true;
            return Build.VERSION.SDK_INT==28 && a.getPackageManager().hasSystemFeature("android.hardware.biometrics.face");
        } catch(RuntimeException ignored) { return false; }
    }
    static void start(Activity a,Mac mac,CancellationSignal cancel,Consumer<Mac> finished) {
        if(Build.VERSION.SDK_INT>=28) {
            Modern.start(a,mac,cancel,finished);
            return;
        }
        FingerprintManager fp=a.getSystemService(FingerprintManager.class);
        fp.authenticate(new FingerprintManager.CryptoObject(mac), cancel,0,
                new FingerprintManager.AuthenticationCallback() {
            @Override public void onAuthenticationSucceeded(FingerprintManager.AuthenticationResult result) {
                finished.accept(result.getCryptoObject()==null?null:result.getCryptoObject().getMac());
            }
            @Override public void onAuthenticationError(int code,CharSequence reason) { finished.accept(null); }
            @Override public void onAuthenticationFailed() { finished.accept(null); }
        },null);
    }
    private static class Modern {
        static boolean available(Activity a) {
            android.hardware.biometrics.BiometricManager manager=a.getSystemService(android.hardware.biometrics.BiometricManager.class);
            return manager!=null && (Build.VERSION.SDK_INT>=30?
                    manager.canAuthenticate(android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG)
                    :manager.canAuthenticate())==0;
        }
        static void start(Activity a,Mac mac,CancellationSignal cancel,Consumer<Mac> finished) {
            BiometricPrompt.Builder b=new BiometricPrompt.Builder(a).setTitle(s(R.string.unlock_board))
                    .setNegativeButton(s(R.string.use_pin),a.getMainExecutor(),(d,i)->finished.accept(null));
            if(Build.VERSION.SDK_INT>=30)
                b.setAllowedAuthenticators(android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG);
            b.build().authenticate(new BiometricPrompt.CryptoObject(mac),cancel,a.getMainExecutor(),
                    new BiometricPrompt.AuthenticationCallback() {
                @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                    finished.accept(result.getCryptoObject()==null?null:result.getCryptoObject().getMac());
                }
                @Override public void onAuthenticationError(int code,CharSequence reason) { finished.accept(null); }
            });
        }
    }
}
