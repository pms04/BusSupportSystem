package application;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

public class PassengerController {

    @FXML private Label userTitleLabel;
    @FXML private Label busInfoLabel;
    @FXML private TextField offStopField;
    @FXML private Button stopReqButton;
    @FXML private ListView<String> alertListView;
    @FXML private Label statusLabel;
    // 💡 채팅 관련 FXML 필드 추가
    @FXML private TextField chatInputField;
    @FXML private ListView<String> chatListView;
    
    private String clientId;
    private String busId;
    private ClientConnector connector;
    private Stage stage;

    /**
     * JavaFX 앱으로부터 초기 데이터 및 Connector 인스턴스를 받습니다.
     */
    public void initData(String clientId, String busId, ClientConnector connector, Stage stage) {
        this.clientId = clientId;
        this.busId = busId;
        this.connector = connector;
        this.stage = stage;
        
        userTitleLabel.setText("승객 " + clientId + " 탑승 정보");
        busInfoLabel.setText("탑승 버스: " + busId);
        
        // ClientConnector의 메시지 핸들러를 이 컨트롤러의 메서드로 설정
        connector.setMessageHandler(this::handleServerResponse);
        
        // 창이 닫힐 때 소켓 연결도 종료하도록 설정
        stage.setOnCloseRequest(e -> connector.closeConnection());
    }

    @FXML
    private void handleReservation() {
        try {
            int offStop = Integer.parseInt(offStopField.getText());
            
            // 3단계 프로토콜: [CMD:RESERVE]|OFF_STOP:20
            String command = String.format("[CMD:RESERVE]|OFF_STOP:%d", offStop);
            
            connector.sendMessage(command);
            statusLabel.setText(offStop + "번 정류장 하차 예약 요청 완료.");
            
        } catch (NumberFormatException e) {
            statusLabel.setText("오류: 하차 정류장 ID는 숫자여야 합니다.");
        }
    }
    
    @FXML
    private void handleStopRequest() {
        // 3단계 프로토콜: [CMD:STOP_REQ]
        String command = "[CMD:STOP_REQ]";
        connector.sendMessage(command);
        statusLabel.setText("하차 벨 요청 (STOP) 전송 완료.");
    }
    
    // 💡 요구사항 2: 채팅 메시지 전송
    @FXML
    private void handleChatSend() {
        String message = chatInputField.getText();
        
        if (message.isEmpty()) {
            statusLabel.setText("오류: 메시지를 입력하세요.");
            return;
        }
        
        // 승객은 운전자(driver+busId)에게만 채팅을 보낸다고 가정
        String targetDriverId = "driver" + this.busId; 
        
        String command = String.format("[CMD:CHAT]|TO_ID:%s|MSG:%s", targetDriverId, message);
        connector.sendMessage(command);
        
        // 채팅 기록 리스트에 메시지 추가
        chatListView.getItems().add("나 (기사님에게): " + message); 
        chatInputField.clear();
        statusLabel.setText("기사님에게 메시지 전송 요청.");
    }

    /**
     * ClientConnector로부터 서버 응답/푸시 알림을 받아 처리합니다.
     */
    public void handleServerResponse(String response) {
        // UI 업데이트는 반드시 Platform.runLater() 내에서 실행해야 합니다.
        Platform.runLater(() -> {
            if (response.startsWith("[CMD:PUSH_ALERT]|TYPE:STOP_APPROACH")) {
                // 하차 임박 푸시 알림 처리
                String stopId = response.split("STOP_ID:")[1];
                String alert = "🔔 하차 임박 알림: 다음 정류장(" + stopId + ")에서 하차 준비하세요.";
                alertListView.getItems().add(0, alert); // 최신 알림을 맨 위에 추가
                statusLabel.setText(alert);
                
            } else if (response.startsWith("[CMD:PUSH_CHAT]")) { // 💡 요구사항 2: 채팅 메시지 수신
                // [CMD:PUSH_CHAT]|FROM:driver7000|MSG:네, 속도를 줄이겠습니다.
                String sender = response.split("FROM:")[1].split("\\|")[0];
                String msg = response.split("MSG:")[1];
                
                String chat = "기사님 (" + sender + "): " + msg;
                chatListView.getItems().add(chat);
                statusLabel.setText("새 채팅 수신: " + chat);
                
            } else if (response.startsWith("응답:")) {
                statusLabel.setText(response.substring(3));
            } else if (response.startsWith("SYSTEM|CONNECTION_LOST")) {
                statusLabel.setText("ERROR: 서버 연결이 끊어졌습니다.");
                stopReqButton.setDisable(true);
            }
        });
    }
}