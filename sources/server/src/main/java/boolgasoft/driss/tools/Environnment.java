package boolgasoft.driss.tools;

import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;

public class Environnment {
    
    public enum OsFamily {
        WINDOWS
        , MACINTOSH
        , LINUX
        , OTHER
    }
    
    private static Environnment mSingleton = null;
    
    private final OsFamily mOsFamily;
    private String mDirPathSeparator;
    private final String mOsName;
    private String mAppPath;
    private final String mUserHomePath;
    private final String mUserDataPath;
    private final String mUserConfigPath;
    private final String mUserLogPath;
    
    private Environnment() {
        URL lUrlTmp;
        Path lPathTmp;
        String lStrTmp;
        
        mOsName = System.getProperty("os.name");
        mDirPathSeparator = "/";
        // Locale.ROOT: in Turkish, "Windows".toUpperCase() is "WİNDOWS" (dotted capital I)
        // and neither the Windows nor the Linux test would match.
        lStrTmp = mOsName.toUpperCase(Locale.ROOT).trim();
        if (lStrTmp.startsWith("MAC")) {
            mOsFamily = OsFamily.MACINTOSH;
        } else if (lStrTmp.startsWith("WINDOWS")) {
            mOsFamily = OsFamily.WINDOWS;
            mDirPathSeparator = "\\";
        } else if (lStrTmp.contains("LINUX")) {
            mOsFamily = OsFamily.LINUX;
        } else {
            mOsFamily = OsFamily.OTHER;
        }
        
        try {
            lUrlTmp = this.getClass().getProtectionDomain().getCodeSource().getLocation();
            lStrTmp = lUrlTmp.toURI().getPath();
            if (lStrTmp.contains(":")) {
                if (lStrTmp.startsWith("/")) {
                    lStrTmp = lStrTmp.substring(1);
                }
            }
            lPathTmp = Paths.get(lStrTmp);
            if (Files.exists(lPathTmp)) {
                if (!Files.isDirectory(lPathTmp)) {
                    lPathTmp = lPathTmp.getParent();
                }
            }
            mAppPath = internalRmDirPathSepAtEnd(lPathTmp.toString());
        } catch (URISyntaxException e) {
            mAppPath = null;
        }
        
        mUserHomePath = internalRmDirPathSepAtEnd(System.getProperty("user.home"));
        
        switch (mOsFamily) {
            case WINDOWS:
                mUserDataPath = internalRmDirPathSepAtEnd(System.getenv("APPDATA"));
                mUserConfigPath = mUserDataPath;
                mUserLogPath = mUserDataPath;
                break;
            case MACINTOSH:
                lStrTmp = mUserHomePath + mDirPathSeparator + "Library";
                mUserDataPath = lStrTmp + mDirPathSeparator + "Application Support";
                mUserConfigPath = lStrTmp + mDirPathSeparator + "Preferences";
                mUserLogPath = lStrTmp + mDirPathSeparator + "Caches";
                break;
            default:
                lStrTmp = mUserHomePath + mDirPathSeparator;
                mUserDataPath = lStrTmp + ".local" + mDirPathSeparator + "share";
                mUserConfigPath = lStrTmp + ".config";
                mUserLogPath = lStrTmp + ".cache";
                break;
        }
    }
    
    private static void init() {
        if (mSingleton == null) {
            mSingleton = new Environnment();
        }
    }
    
    private String internalRmDirPathSepAtEnd(String pStrPath) {
        String lRetPath;
        int lPathLen, lSepLen;
        
        lRetPath = pStrPath;
        if (lRetPath != null) {
            
            if (lRetPath.endsWith(mDirPathSeparator)) {
                lPathLen = lRetPath.length();
                lSepLen = mDirPathSeparator.length();
                if (lPathLen > lSepLen) {
                    lRetPath = lRetPath.substring(0, lPathLen - lSepLen);
                } else {
                    lRetPath = "";
                }
            }
        }
        
        return lRetPath;
    }
    
    public static String getOsName() {
        init();
        
        return mSingleton.mOsName;
    }
    
    public static OsFamily getOsFamily() {
        init();
        
        return mSingleton.mOsFamily;
    }
    
    public static boolean isWindows() {
        init();
        
        return (mSingleton.mOsFamily == OsFamily.WINDOWS);
    }
    
    public static String getDirPathSeparator() {
        init();
        
        return mSingleton.mDirPathSeparator;
    }
    
    public static String rmDirPathSepAtEnd(String pStrPath) {
        init();
        
        return mSingleton.internalRmDirPathSepAtEnd(pStrPath);
    }
    
    public static String getAppPath() {
        init();
        
        return mSingleton.mAppPath;
    }
    
    public static String getUserHomePath() {
        init();
        
        return mSingleton.mUserHomePath;
    }
    
    public static String getUserDataPath() {
        init();
        
        return mSingleton.mUserDataPath;
    }
    
    public static String getUserConfigPath() {
        init();
        
        return mSingleton.mUserConfigPath;
    }
    
    public static String getUserLogPath() {
        init();
        
        return mSingleton.mUserLogPath;
    }
}
