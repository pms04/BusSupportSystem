package application;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

public class DriverController {

    @FXML private Label busTitleLabel;
    @FXML private TextField currentStopField;
    @FXML private TextField nextStopField;
    @FXML private Button reportButton;
    @FXML private ListView<String> requestListView;
    @FXML private Label statusLabel;
    // 💡 채팅 관련 FXML 필드 추가
    @FXML private TextField chatTargetIdField;
    @FXML private TextField chatInputField;
    @FXML private ListView<String> chatListView;
    
    private String clientId;
    private String busId;
    private ClientConnector connector;
    private Stage stage;

    public void initData(String clientId, String busId, ClientConnector connector, Stage stage) {
        this.clientId = clientId;
        this.busId = busId;
        this.connector = connector;
        this.stage = stage;
        
        busTitleLabel.setText("버스 " + busId + " 운행 정보 (기사: " + clientId + ")");
        
        // ClientConnector의 메시지 핸들러를 이 컨트롤러의 메서드로 설정
        connector.setMessageHandler(this::handleServerResponse);
        
        // 창이 닫힐 때 소켓 연결 종료
        stage.setOnCloseRequest(e -> connector.closeConnection());
    }

    @FXML
    private void handleLocationReport() {
        try {
            int currentStop = Integer.parseInt(currentStopField.getText());
            int nextStop = Integer.parseInt(nextStopField.getText());
            
            String command = String.format("[CMD:BUS_LOC]|CURR_STOP:%d|NEXT_STOP:%d", currentStop, nextStop);
            
            connector.sendMessage(command);
            statusLabel.setText("위치 보고 완료: 현재 " + currentStop + ", 다음 " + nextStop);
            
        } catch (NumberFormatException e) {
            statusLabel.setText("오류: 정류장 ID는 숫자여야 합니다.");
        }
    }
    
    // 💡 요구사항 2: 채팅 메시지 전송
    @FXML
    private void handleChatSend() {
        String targetId = chatTargetIdField.getText();
        String message = chatInputField.getText();
        
        if (targetId.isEmpty() || message.isEmpty()) {
            statusLabel.setText("오류: 대상 ID와 메시지를 입력하세요.");
            return;
        }
        
        String command = String.format("[CMD:CHAT]|TO_ID:%s|MSG:%s", targetId, message);
        connector.sendMessage(command);
        
        // 채팅 기록 리스트에 메시지 추가
        chatListView.getItems().add("나 (" + targetId + "에게): " + message); 
        chatInputField.clear();
        statusLabel.setText(targetId + "에게 메시지 전송 요청.");
    }
    
    public void handleServerResponse(String response) {
        Platform.runLater(() -> {
            if (response.startsWith("[CMD:PUSH_ALERT]|TYPE:STOP_REQ")) {
                // 하차 요청 푸시 알림 처리
                String userId = response.split("USER_ID:")[1];
                String alert = "🔴 하차 요청! 승객 ID: " + userId;
                requestListView.getItems().add(0, alert);
                statusLabel.setText(alert);
                
            } else if (response.startsWith("[CMD:PUSH_CHAT]")) { // 💡 요구사항 2: 채팅 메시지 수신
                // [CMD:PUSH_CHAT]|FROM:userB|MSG:기사님 속도를 줄여주세요
                String sender = response.split("FROM:")[1].split("\\|")[0];
                String msg = response.split("MSG:")[1];
                
                String chat = "승객 " + sender + ": " + msg;
                chatListView.getItems().add(chat);
                statusLabel.setText("새 채팅 수신: " + chat);

            } else if (response.startsWith("응답:")) {
                statusLabel.setText(response.substring(3));
            } else if (response.startsWith("SYSTEM|CONNECTION_LOST")) {
                statusLabel.setText("ERROR: 서버 연결이 끊어졌습니다.");
                reportButton.setDisable(true);
            }
        });
    }
}