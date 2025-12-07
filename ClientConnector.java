package application;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.function.Consumer;

public class ClientConnector extends Thread {
    private static final String SERVER_IP = "127.0.0.1";
    // 💡 포트 8891로 변경
    private static final int PORT = 8942; 
    
    private Socket socket;
    private PrintWriter out;
    private BufferedReader in;
    private Consumer<String> messageHandler; // 메시지 수신 핸들러
    
    // 이외 필드 (clientId, password, clientType, busId 등)는 생략

    public ClientConnector(String clientId, String password, String clientType, String busId, Consumer<String> handler) {
        // 필드 초기화 로직은 그대로 유지
        this.messageHandler = handler; 
        
        try {
            this.socket = new Socket(SERVER_IP, PORT);
            this.out = new PrintWriter(socket.getOutputStream(), true);
            this.in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            
            // 1. 초기 인증 메시지 전송
            String initialMsg = "INITIAL|TYPE:" + clientType + "|ID:" + clientId + "|PW:" + password + "|BUS_ID:" + busId;
            out.println(initialMsg);
            
            // 2. 서버 응답 확인 (로그인 결과)
            String loginResult = in.readLine();
            
            if (loginResult != null && loginResult.startsWith("LOGIN_SUCCESS")) {
                handler.accept(loginResult); // LoginController에 성공 메시지 전달
                start(); // 로그인 성공 시 리스너 스레드 시작
            } else {
                handler.accept(loginResult != null ? loginResult : "LOGIN_FAIL|SERVER_DISCONNECTED");
                closeConnection();
            }

        } catch (IOException e) {
            handler.accept("LOGIN_FAIL|CONNECTION_ERROR: " + e.getMessage());
            System.err.println("서버 연결 실패: " + e.getMessage());
        }
    }

    @Override
    public void run() {
        try {
            String serverMessage;
            while ((serverMessage = in.readLine()) != null) {
                // 수신된 메시지를 현재 messageHandler로 전달
                if (messageHandler != null) {
                    messageHandler.accept(serverMessage);
                }
            }
        } catch (IOException e) {
            if (messageHandler != null) {
                messageHandler.accept("SYSTEM|CONNECTION_LOST");
            }
            System.out.println("서버 연결 종료됨.");
        } finally {
            closeConnection();
        }
    }

    public void setMessageHandler(Consumer<String> newHandler) {
        this.messageHandler = newHandler;
    }

    public void sendMessage(String message) {
        if (out != null) {
            out.println(message);
        }
    }

    public void closeConnection() {
        try {
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
        } catch (IOException e) {
            // 무시
        }
    }
}