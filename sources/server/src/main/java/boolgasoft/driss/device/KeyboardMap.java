package boolgasoft.driss.device;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;

/**
 * The keyboard map of a layout: for each character, the keys that type it (evdev codes).
 * Computed from the system (TableBuilder), kept in memory only; its header says where it
 * comes from, for the log.
 */
public class KeyboardMap extends HashMap<Integer, KeyboardActionSequence> {

    // Header: what the map is, for the log.
    public static final String HEADER_CODES = "codes";
    public static final String HEADER_OS = "os";
    public static final String HEADER_LAYOUT = "layout";
    public static final String HEADER_ORIGIN = "origin";
    public static final String HEADER_DATE = "date";

    public static final String ORIGIN_COMPUTED = "computed";

    /** evdev codes, the same on the three systems. */
    public static final String CODES_EVDEV = "evdev";

    private LinkedHashMap<String, String> mHeader = new LinkedHashMap<>();

    public KeyboardMap() {
        mHeader.put(HEADER_CODES, CODES_EVDEV);
    }

    public void setHeader(String pKey, String pValue) {
        mHeader.put(pKey, (pValue == null) ? "" : pValue.replace('\n', ' '));
    }

    /** The header value, or "?" if absent. */
    public String getHeader(String pKey) {
        return mHeader.getOrDefault(pKey, "?");
    }

    @Override
    public KeyboardActionSequence put(Integer pUnicodeChar, KeyboardActionSequence pKeybActionSeq) {
        pKeybActionSeq.check();
        
        return super.put(pUnicodeChar, pKeybActionSeq);
    }
    
    @Override
    public KeyboardActionSequence replace(Integer pUnicodeChar, KeyboardActionSequence pKeybActionSeq) {
        pKeybActionSeq.check();
        
        return super.replace(pUnicodeChar, pKeybActionSeq);
    }
    
    @Override
    public KeyboardMap clone() {
        KeyboardMap lClone = (KeyboardMap)super.clone();
        lClone.mHeader = new LinkedHashMap<>(mHeader);
        return lClone;
    }
    
    public ArrayList<KeyboardActionSequence> cloneValues() {
        Collection<KeyboardActionSequence> lColl;
        ArrayList<KeyboardActionSequence> lRetList;
        
        lRetList = new ArrayList<>();
        lColl = super.values();
        for (KeyboardActionSequence lKebActionSeqFe : lColl) {
            lRetList.add(lKebActionSeqFe.clone());
        }
        
        return lRetList;
    }
}
