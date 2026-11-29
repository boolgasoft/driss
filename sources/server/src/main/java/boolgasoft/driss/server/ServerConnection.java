package boolgasoft.driss.server;

import boolgasoft.driss.protocol.CommandConnection;
import boolgasoft.driss.protocol.SocketTransport;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;

public class ServerConnection {

    private final int mListeningPort;
    private ServerSocket mServerSocket;
    /** Read by the accept thread too. */
    private volatile boolean mIsClosing;
    private boolean mIsStarted;
    private final ArrayList<ServerSession> mSessionList;

    public ServerConnection(int pListeningPort) {
        super();

        mListeningPort = pListeningPort;
        mIsClosing = false;
        mIsStarted = false;
        mSessionList = new ArrayList<>();
    }
    
    public int getListeningPort() {
        return mListeningPort;
    }

    /** False when the port could not be opened (or the server has stopped). */
    public boolean isListening() {
        return mServerSocket != null && !mServerSocket.isClosed();
    }

    public void startAsync() throws IOException {
        if (mIsStarted) {
            throw new IllegalStateException("Already Started");
        }
        mIsStarted = true;
        
        mServerSocket = new ServerSocket(mListeningPort);
        
        new Thread(()  -> {
            Socket lSocket;
            ServerSession lSrvSess;
            
            try {
                while (true) {
                    
                    //"accept" method blocks until a connection is made
                    lSocket = mServerSocket.accept();
                    
                    lSrvSess = new ServerSession(new CommandConnection(new SocketTransport(lSocket)));
                    
                    //"lSrvSess.startAsync()" processes all commands sended by
                    //the connected client until it logs out
                    //This is non blocking (asynchronous), so the server can
                    //manage several clients at same time
                    //(each client has their own server session)
                    lSrvSess.startAsync();
                    
                    cleanDeadSessions();
                    mSessionList.add(lSrvSess);
                }
            } catch (IOException e) {
                if (!mIsClosing) {
                    this.close();
                    e.printStackTrace();
                }
            } finally {
                mIsClosing = false;
            }
        }).start();
    }
    
    private void cleanDeadSessions() {
        boolean lFound;
        ServerSession lSession;
        
        synchronized (mSessionList) {
            lFound = true;
            while (lFound) {
                lFound = false;
                for (int i = 0; i < mSessionList.size(); i++) {
                    lSession = mSessionList.get(i);
                    if (!lSession.isStarted()) {
                        lSession.close();
                        mSessionList.remove(i);
                        lFound = true;
                        break;
                    }
                }
            }
        }
    }
    
    public void close() {
        if (!mIsStarted) {
            return;
        }
        if (mIsClosing) {
            return;
        }
        mIsClosing = true;

        // null when the port could not be opened: started, but never listening
        if (mServerSocket != null) {
            try {
                mServerSocket.close();
            } catch (IOException e) {
                if (!mServerSocket.isClosed()) {
                    e.printStackTrace();
                }
            }
        }
        
        for (int i = 0; i < mSessionList.size(); i++) {
            mSessionList.get(i).close();
        }
    }
    
    

}
