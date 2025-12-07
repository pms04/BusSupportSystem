package application;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

public class LoginController {
    
    // 💡 ClientConnector의 상수 재사용
    private static final String SERVER_IP = "127.0.0.1";
    // 💡 서버의 포트와 동일해야 함 (BusServer.java의 PORT 값 확인)
    private static final int PORT = 8900; 
    
    @FXML private TextField idField;
    @FXML private PasswordField passwordField;
    @FXML private ComboBox<String> typeComboBox;
    @FXML private TextField busIdField;
    @FXML private Label statusLabel;

    private BusClientApp app;
    private ClientConnector currentConnector; 

    public void setApp(BusClientApp app) {
        this.app = app;
    }

    @FXML
    public void initialize() {
        typeComboBox.getItems().addAll("PASSENGER", "DRIVER");
        typeComboBox.setValue("PASSENGER"); // 기본값 설정
    }

    @FXML
    private void handleLogin() {
        String clientId = idField.getText().trim();
        String password = passwordField.getText();
        String type = typeComboBox.getValue();
        String busId = busIdField.getText().trim();
        
        if (clientId.isEmpty() || password.isEmpty() || type == null) {
            statusLabel.setText("오류: 모든 필수 정보를 입력하세요.");
            return;
        }
        if ("DRIVER".equals(type) && busId.isEmpty()) {
            statusLabel.setText("오류: DRIVER 유형은 버스 ID를 입력해야 합니다.");
            return;
        }
        
        statusLabel.setText("연결 중...");

        // 기존 연결이 있으면 닫음
        if (currentConnector != null) {
            currentConnector.closeConnection();
        }

        // ClientConnector 초기화 및 인스턴스 저장 (로그인 시도는 INITIAL 명령 전송)
        currentConnector = new ClientConnector(
            clientId, 
            password, 
            type, 
            busId, 
            this::handleServerResponse // 초기 서버 응답 핸들러
        );
    }
    
    // 💡 추가된 부분: 회원가입 처리 메서드
    @FXML
    private void handleSignup() {
        String clientId = idField.getText().trim();
        String password = passwordField.getText();
        String type = typeComboBox.getValue();
        String busId = busIdField.getText().trim();
        
        if (clientId.isEmpty() || password.isEmpty() || type == null) {
            statusLabel.setText("오류: 모든 필수 정보를 입력하세요.");
            return;
        }
        if ("DRIVER".equals(type) && busId.isEmpty()) {
            statusLabel.setText("오류: DRIVER 유형은 버스 ID를 입력해야 합니다.");
            return;
        }

        // 기존 연결이 있으면 닫음
        if (currentConnector != null) {
            currentConnector.closeConnection();
            currentConnector = null; // 재설정
        }
        
        statusLabel.setText("회원가입 요청 중...");

        // 회원가입은 일회성 통신이므로 임시 소켓 연결을 사용 (ClientConnector의 스레드 오버헤드 방지)
        new Thread(() -> {
            try (Socket socket = new Socket(SERVER_IP, PORT);
                 PrintWriter out = new PrintWriter(socket.getOutputStream(), true);
                 BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()))) {

                // SIGNUP|TYPE:PASSENGER|ID:userC|PW:5678|BUS_ID:7000
                String bIdForMsg = busId.isEmpty() ? "N/A" : busId;
                String signupMsg = String.format("SIGNUP|TYPE:%s|ID:%s|PW:%s|BUS_ID:%s", 
                                                type, clientId, password, bIdForMsg);
                out.println(signupMsg);

                // 서버 응답 확인
                String response = in.readLine();
                
                // JavaFX 스레드에서 UI 업데이트
                Platform.runLater(() -> {
                    if (response != null && response.startsWith("SIGNUP_SUCCESS")) {
                        statusLabel.setText("✅ 회원가입 성공! 이제 로그인하세요.");
                    } else if (response != null && response.startsWith("SIGNUP_FAIL")) {
                        String reason = response.split("\\|").length > 1 ? response.split("\\|")[1] : "알 수 없는 오류";
                        statusLabel.setText("❌ 회원가입 실패: " + reason);
                    } else {
                        statusLabel.setText("❌ 서버 응답 오류.");
                    }
                });

            } catch (IOException e) {
                Platform.runLater(() -> statusLabel.setText("❌ 연결 오류: 서버에 연결할 수 없습니다."));
                System.err.println("Sign-up connection error: " + e.getMessage());
            }
        }).start();
    }
    
    /**
     * ClientConnector로부터 서버 응답을 받아 처리하는 메서드 (로그인 결과 처리 전용)
     */
    private void handleServerResponse(String response) {
        Platform.runLater(() -> {
            if (response.startsWith("LOGIN_SUCCESS")) {
                statusLabel.setText("로그인 성공!");
                
                // 로그인 성공 정보를 파싱
                String[] parts = response.split("\\|");
                String type = parts[1].split(":")[1];
                String busId = parts.length > 2 ? parts[2].split(":")[1] : busIdField.getText();
                
                // currentConnector 인스턴스를 메인 화면으로 전달
                app.showMainScreen(type, idField.getText(), busId, currentConnector);
                
            } else if (response.startsWith("LOGIN_FAIL")) {
                statusLabel.setText("로그인 실패: " + response.split("\\|")[1]);
                if (currentConnector != null) currentConnector.closeConnection();
            }
        });
    }
}