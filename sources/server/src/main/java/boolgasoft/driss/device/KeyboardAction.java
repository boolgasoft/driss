package boolgasoft.driss.device;

public class KeyboardAction {
    
    public enum State {
        Up
        , Down
        , Press
    }
    
    private final int mCode;
    
    private final State mState;
    
    public KeyboardAction(int pCode, State pSate) {
        mCode = pCode;
        mState = pSate;
    }
    
    public int getCode() {
        return mCode;
    }
    
    public State getSate() {
        return mState;
    }
    
    @Override
    public KeyboardAction clone() {
      return new KeyboardAction(mCode, mState);
    }
    
}
