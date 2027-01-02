package space.calisil.proxboard;

import android.content.*;
import android.security.keystore.*;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.Arrays;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import org.json.JSONObject;

/** One device-local gate. Only a complete, authenticated ticket can be remembered. */
final class Vault {
    private static final String STORE="AndroidKeyStore", PIN="pb.local.pin.v1",
            BIO="pb.local.bio.v1", SESSION="pb.local.session.v1";
    private final SharedPreferences data;
    private long written;
    Vault(Context context) { data=context.getSharedPreferences("access",Context.MODE_PRIVATE); }
    boolean enabled() { return data.contains("verifier"); }
    boolean biometric() { return enabled() && data.getBoolean("bio",false); }
    boolean remember() { return enabled() && data.getBoolean("remember",false); }
    boolean hasSession() { return remember() && data.contains("box"); }
    int waitSeconds() { return AccessRules.remaining(data.getLong("until",0),System.currentTimeMillis()); }

    private static String encode(byte[] bytes) { return Base64.encodeToString(bytes,Base64.NO_WRAP); }
    private byte[] get(String name) { return Base64.decode(data.getString(name,""),Base64.NO_WRAP); }
    private static KeyStore keys() throws Exception {
        KeyStore k=KeyStore.getInstance(STORE);
        k.load(null);
        return k;
    }
    private static SecretKey key(String alias,boolean create) throws Exception {
        SecretKey existing=(SecretKey)keys().getKey(alias,null);
        if(existing!=null) return existing;
        if(!create) throw new InvalidKeyException();
        boolean session=SESSION.equals(alias);
        KeyGenerator generator=KeyGenerator.getInstance(session?KeyProperties.KEY_ALGORITHM_AES:
                KeyProperties.KEY_ALGORITHM_HMAC_SHA256,STORE);
        KeyGenParameterSpec.Builder spec=new KeyGenParameterSpec.Builder(alias,session?
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT : KeyProperties.PURPOSE_SIGN)
                .setKeySize(256);
        if(session) spec.setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE);
        else spec.setDigests(KeyProperties.DIGEST_SHA256);
        if(BIO.equals(alias)) spec.setUserAuthenticationRequired(true).setInvalidatedByBiometricEnrollment(true);
        generator.init(spec.build());
        return generator.generateKey();
    }
    private static void remove(String alias) {
        try { keys().deleteEntry(alias); } catch(Exception ignored) {}
    }
    private static byte[] verifier(String digits,byte[] salt,boolean create) throws Exception {
        Mac mac=Mac.getInstance("HmacSHA256");
        mac.init(key(PIN,create));
        mac.update(salt);
        byte[] bytes=digits.getBytes(StandardCharsets.US_ASCII);
        try { return mac.doFinal(bytes); }
        finally { Arrays.fill(bytes,(byte)0); }
    }
    boolean verify(String digits) throws Exception {
        if(!enabled() || waitSeconds()!=0) return false;
        if(AccessRules.valid(digits) && MessageDigest.isEqual(get("verifier"),verifier(digits,get("salt"),false))) {
            success();
            return true;
        }
        int count=Math.min(20,data.getInt("errors",0)+1);
        data.edit().putInt("errors",count).putLong("until",System.currentTimeMillis()+AccessRules.penalty(count)).commit();
        return false;
    }
    void success() { data.edit().remove("errors").remove("until").apply(); }
    Mac biometricMac() throws Exception {
        if(!biometric()) throw new InvalidKeyException();
        Mac mac=Mac.getInstance("HmacSHA256");
        mac.init(key(BIO,false));
        return mac;
    }

    void configure(String newPin,boolean bio,boolean remember,PveClient client) throws Exception {
        if(!enabled() && newPin.isEmpty()) throw new InvalidKeyException();
        SharedPreferences.Editor edit=data.edit();
        if(!newPin.isEmpty()) {
            if(!AccessRules.valid(newPin)) throw new IllegalArgumentException();
            byte[] salt=new byte[32];
            new SecureRandom().nextBytes(salt);
            edit.putString("salt",encode(salt)).putString("verifier",encode(verifier(newPin,salt,true)));
        }
        if(bio && !biometric()) { remove(BIO); key(BIO,true); }
        if(remember) seal(client,edit);
        else edit.remove("box").remove("iv");
        if(!edit.putBoolean("bio",bio).putBoolean("remember",remember).commit()) throw new java.io.IOException();
        if(!bio) remove(BIO);
        if(!remember) remove(SESSION);
    }

    private void seal(PveClient client,SharedPreferences.Editor edit) throws Exception {
        JSONObject snapshot=client.snapshot();
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE,key(SESSION,true));
        byte[] plain=snapshot.toString().getBytes(StandardCharsets.UTF_8);
        try {
            edit.putString("box",encode(c.doFinal(plain))).putString("iv",encode(c.getIV()));
            written=snapshot.getLong("time");
        } finally { Arrays.fill(plain,(byte)0); }
    }
    void save(PveClient client) throws Exception {
        if(!remember() || (written==client.issued() && hasSession())) return;
        SharedPreferences.Editor edit=data.edit();
        seal(client,edit);
        edit.apply();
    }
    PveClient restore() throws Exception {
        if(!hasSession()) throw new InvalidKeyException();
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE,key(SESSION,false),new GCMParameterSpec(128,get("iv")));
        byte[] bytes=c.doFinal(get("box"));
        try {
            PveClient client=PveClient.resume(new JSONObject(new String(bytes,StandardCharsets.UTF_8)));
            written=client.issued();
            return client;
        } finally { Arrays.fill(bytes,(byte)0); }
    }
    void forget() {
        written=0;
        data.edit().remove("box").remove("iv").remove("remember").commit();
        remove(SESSION);
    }
    void disable() {
        data.edit().clear().commit();
        written=0;
        remove(SESSION); remove(BIO); remove(PIN);
    }
}
