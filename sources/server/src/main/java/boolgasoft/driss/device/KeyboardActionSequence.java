package boolgasoft.driss.device;

import java.util.ArrayList;
import java.util.HashMap;

public class KeyboardActionSequence extends ArrayList<KeyboardAction> {
    
    @Override
    public KeyboardActionSequence clone() {
        KeyboardActionSequence lRetSeq;
        
        lRetSeq = new KeyboardActionSequence();
        for (KeyboardAction lKeybActionFe : this) {
            lRetSeq.add(lKeybActionFe.clone());
        }
        
        return lRetSeq;
    }
    
    public KeyboardActionSequence cloneAndAdd(KeyboardActionSequence pKeybActionSeq) {
        KeyboardActionSequence lRetSeq;
        
        lRetSeq = new KeyboardActionSequence();
        for (KeyboardAction lKeybActionFe : this) {
            lRetSeq.add(lKeybActionFe.clone());
        }
        for (KeyboardAction lKeybActionFe : pKeybActionSeq) {
            lRetSeq.add(lKeybActionFe.clone());
        }
        
        return lRetSeq;
    }
    
    public void check() {
        int lKeyCode, lUpDownCheck;
        KeyboardAction.State lKeybState;
        HashMap<Integer, Integer> lCheckMap;
        
        if (this.isEmpty()) {
            throw new KeyboardActionSequenceException("No Keyboard Action Found");
        }
        
        lCheckMap = new HashMap<>();
        for (KeyboardAction lKeybActionFe : this) {
            lKeyCode = lKeybActionFe.getCode();
            if (lKeyCode < 0) {
                throw new KeyboardActionSequenceException("Bad Key Code Value Found");
            }
            lKeybState = lKeybActionFe.getSate();
            if (lKeybState == KeyboardAction.State.Up) {
                if (lCheckMap.containsKey(lKeyCode)) {
                    lUpDownCheck = lCheckMap.get(lKeyCode) + 1;
                    if (lUpDownCheck == 0) {
                        lCheckMap.remove(lKeyCode);
                    } else {
                        lCheckMap.replace(lKeyCode, lUpDownCheck);
                    }
                } else {
                    lUpDownCheck = 1;
                    lCheckMap.put(lKeyCode, lUpDownCheck);
                }
            } else if (lKeybState == KeyboardAction.State.Down) {
                if (lCheckMap.containsKey(lKeyCode)) {
                    lUpDownCheck = lCheckMap.get(lKeyCode) - 1;
                    if (lUpDownCheck == 0) {
                        lCheckMap.remove(lKeyCode);
                    } else {
                        lCheckMap.replace(lKeyCode, lUpDownCheck);
                    }
                } else {
                    lUpDownCheck = -1;
                    lCheckMap.put(lKeyCode, lUpDownCheck);
                }
            }
        }
        if (!lCheckMap.isEmpty()) {
            throw new KeyboardActionSequenceException("Bad Key State (Up/Down) Sequence");
        }
    }
    
    
    
}
