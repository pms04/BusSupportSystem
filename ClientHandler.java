package application;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.sql.SQLException;
import java.util.List;

public class ClientHandler implements Runnable {
    private Socket clientSocket;
    private PrintWriter out;
    private BufferedReader in;
    private String clientId = "TEMP_ID"; 
    private String clientType; 
    private String busId;
    private BusDAO busDAO; 

    public ClientHandler(Socket socket, BusDAO dao) {
        this.clientSocket = socket;
        this.busDAO = dao;
    }

    public void sendMessage(String message) {
        if (out != null) {
            out.println(message);
        }
    }

    @Override
    public void run() {
        boolean authenticated = false;
        String password = null; 

        try {
            out = new PrintWriter(clientSocket.getOutputStream(), true);
            in = new BufferedReader(new InputStreamReader(clientSocket.getInputStream()));

            // 1. 초기 메시지 수신 (로그인 또는 회원가입)
            String initialMsg = in.readLine();
            if (initialMsg == null) return;
            
            // 💡 추가된 부분: 회원가입 명령 처리
            if (initialMsg.startsWith("SIGNUP")) {
                // SIGNUP|TYPE:PASSENGER|ID:userC|PW:5678|BUS_ID:N/A
                String[] parts = initialMsg.split("\\|");
                String type = parts[1].split(":")[1];
                String id = parts[2].split(":")[1];
                String pw = parts[3].split(":")[1]; 
                String bId = parts[4].split(":")[1]; 

                System.out.println("🆕 회원가입 요청 수신: ID=" + id + ", Type=" + type);
                
                try {
                    // DB에 사용자 등록 시도
                    if (busDAO.registerUser(id, pw, type)) {
                        // 운전자 등록 시, BusRoutes 테이블에도 기본 정보 추가
                        if ("DRIVER".equals(type) && !"N/A".equals(bId)) {
                             busDAO.registerBusRoute(bId, id);
                        }
                        sendMessage("SIGNUP_SUCCESS");
                        System.out.println("✅ 회원가입 성공: " + id);
                    } else {
                        // ID 중복 등으로 실패
                        sendMessage("SIGNUP_FAIL|ID_TAKEN");
                        System.out.println("❌ 회원가입 실패: ID 중복");
                    }
                } catch (SQLException e) {
                    System.err.println("❌ DB 오류 (회원가입): " + e.getMessage());
                    sendMessage("SIGNUP_FAIL|DB_ERROR");
                }
                
                // 회원가입 처리가 완료되면 연결 종료 (메인 루프 진입 방지)
                return; 
            }
            
            // 💡 기존 로그인 (INITIAL) 명령 처리
            if (initialMsg.startsWith("INITIAL")) {
                
                String[] parts = initialMsg.split("\\|");
                this.clientType = parts[1].split(":")[1];
                this.clientId = parts[2].split(":")[1];
                password = parts[3].split(":")[1]; // PW
                this.busId = parts[4].split(":")[1]; // BUS_ID
                
                // 2. DB 인증
                authenticated = busDAO.checkUserCredentials(this.clientId, password);
    
                if (authenticated) {
                    // 3. 인증 성공 시 서버에 클라이언트 등록 및 성공 메시지 전송
                    BusServer.addClient(this.clientId, this);
                    String successMsg = String.format("LOGIN_SUCCESS|TYPE:%s|BUS_ID:%s", this.clientType, this.busId);
                    sendMessage(successMsg);
                    System.out.println("✅ 로그인 성공: " + this.clientId);
                } else {
                    // 4. 인증 실패 시 실패 메시지 전송 및 스레드 종료
                    sendMessage("LOGIN_FAIL|INVALID_CREDENTIALS");
                    System.out.println("❌ 로그인 실패: " + this.clientId);
                    return; // 스레드 종료
                }
            } else {
                 // 알 수 없는 초기 명령 처리
                sendMessage("LOGIN_FAIL|UNKNOWN_COMMAND");
                return;
            }
            

            // 5. 인증 성공 후 클라이언트로부터 명령 수신 및 처리 (메인 루프)
            String clientCommand;
            while ((clientCommand = in.readLine()) != null) {
                // ... (기존 예약, 하차 요청, 위치 보고, 채팅 로직은 그대로 유지)
                
                String command = clientCommand.trim();
                System.out.println("⬅️ " + clientId + " 수신: " + command);
                
                try {
                    if (command.startsWith("[CMD:RESERVE]") && "PASSENGER".equals(clientType)) {
                        // 승객 하차 예약
                        String offStopStr = command.split("\\|")[1].split(":")[1];
                        int offStop = Integer.parseInt(offStopStr);
                        String routeId = this.busId; // 임시로 버스 ID를 노선 ID로 사용
                        
                        Reservation reservation = new Reservation(this.clientId, routeId, offStop);
                        busDAO.saveReservation(reservation);
                        
                        sendMessage("응답: 하차 정류장 " + offStop + " 예약 완료.");
                        
                        // 운전자에게 알림
                        BusServer.sendDriverAlert(this.busId, 
                                String.format("[CMD:PUSH_ALERT]|TYPE:RESERVATION_NOTICE|USER_ID:%s|STOP_ID:%d", 
                                        this.clientId, offStop));
                        
                    } else if (command.startsWith("[CMD:STOP_REQ]") && "PASSENGER".equals(clientType)) {
                        // 승객 하차 벨 요청
                        BusServer.sendDriverAlert(this.busId, 
                                String.format("[CMD:PUSH_ALERT]|TYPE:STOP_REQ|USER_ID:%s", this.clientId));
                        sendMessage("응답: 하차 벨 요청 전송 완료.");
                        
                    } else if (command.startsWith("[CMD:BUS_LOC]") && "DRIVER".equals(clientType)) {
                        // 운전자 위치 보고
                        String currStopStr = command.split("\\|")[1].split(":")[1];
                        String nextStopStr = command.split("\\|")[2].split(":")[1];
                        int currStop = Integer.parseInt(currStopStr);
                        int nextStop = Integer.parseInt(nextStopStr);
            
                        System.out.println("🌐 위치 보고: " + busId + ", 다음 정류장 " + nextStop);
                        
                        // 1. DB에 위치 업데이트
                        busDAO.updateBusLocation(this.busId, currStop, nextStop);
                        
                        // 2. 하차 임박 알림 대상 조회 및 푸시
                        List<String> alertTargets = busDAO.getPassengersToAlert(this.busId, nextStop);
                        
                        if (!alertTargets.isEmpty()) {
                            String alertMsg = "[CMD:PUSH_ALERT]|TYPE:STOP_APPROACH|STOP_ID:" + nextStop;
                            for (String passengerId : alertTargets) {
                                BusServer.sendToClient(passengerId, alertMsg);
                            }
                            System.out.println("🔔 하차 임박 알림 전송 대상: " + alertTargets.size() + "명");
                        }
            
                        sendMessage("응답: 위치 보고 완료.");
                        
                    } else if (command.startsWith("[CMD:CHAT]")) { 
                        // [CMD:CHAT]|TO_ID:userB|MSG:메시지
                        String targetId = command.split("\\|")[1].split(":")[1];
                        String message = command.split("\\|")[2].split(":")[1];
                        
                        String pushMsg = String.format("[CMD:PUSH_CHAT]|FROM:%s|MSG:%s", this.clientId, message);
                        
                        BusServer.sendToClient(targetId, pushMsg);
                        
                        System.out.println("💬 채팅 전송: " + this.clientId + " -> " + targetId);
                        sendMessage("응답: 메시지 전송 완료.");
                        
                    } else {
                        sendMessage("ERROR|UNKNOWN_COMMAND");
                    }
                } catch (SQLException e) {
                    System.err.println("❌ DB 처리 오류: " + e.getMessage());
                    sendMessage("ERROR|DB_OPERATION_FAILED");
                } catch (Exception e) {
                    System.err.println("❌ 명령 처리 중 오류: " + e.getMessage());
                    e.printStackTrace();
                    sendMessage("ERROR|PROTOCOL_PARSE_FAILED");
                }
            }
            
        } catch (IOException e) {
            System.out.println("클라이언트 연결 종료: " + clientId + " - " + e.getMessage());
        } finally {
            if (authenticated) {
                BusServer.removeClient(clientId); // 인증된 경우에만 목록에서 제거
            }
            try {
                if (in != null) in.close();
                if (out != null) out.close();
                if (clientSocket != null) clientSocket.close();
            } catch (IOException e) {
                System.err.println("소켓 정리 오류: " + e.getMessage());
            }
        }
    }
}