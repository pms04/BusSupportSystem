package application;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ConcurrentHashMap;

public class BusServer {
    // 💡 포트 8891로 변경
    private static final int PORT = 8942; 
    private static ConcurrentHashMap<String, ClientHandler> clientMap = new ConcurrentHashMap<>(); 
    private static BusDAO busDAO = new BusDAO(); 

    public static void main(String[] args) {
        System.out.println("🚌 버스 시뮬레이터 서버 시작...");
        
        try {
            ServerSocket serverSocket = new ServerSocket();
            serverSocket.setReuseAddress(true); 
            serverSocket.bind(new InetSocketAddress(PORT));
            
            System.out.println("✅ 서버가 포트 " + PORT + "에서 대기 중입니다.");
            
            while (true) {
                Socket clientSocket = serverSocket.accept();
                ClientHandler handler = new ClientHandler(clientSocket, busDAO); 
                new Thread(handler).start();
            }
        } catch (IOException e) {
            System.err.println("❌ 서버 소켓 오류: " + e.getMessage());
        }
    }

    public static void sendToClient(String clientId, String message) {
        ClientHandler handler = clientMap.get(clientId);
        if (handler != null) {
            handler.sendMessage(message);
        }
    }
    
    /**
     * 특정 버스의 운전자에게만 알림을 보냅니다.
     */
    public static void sendDriverAlert(String busId, String message) {
        // 운전자 ID는 "driver" + busId 형식이라고 가정
        String driverId = "driver" + busId; 
        ClientHandler handler = clientMap.get(driverId);
        if (handler != null) {
            handler.sendMessage(message);
            System.out.println("🔔 운전자 알림 전송: " + driverId);
        } else {
            System.out.println("⚠️ 운전자 클라이언트(" + driverId + ")를 찾을 수 없어 알림을 전송하지 못했습니다.");
        }
    }
    
    public static void addClient(String clientId, ClientHandler handler) {
        clientMap.put(clientId, handler);
        System.out.println("➡️ 클라이언트 접속: " + clientId + " (현재 접속 수: " + clientMap.size() + ")");
    }

    public static void removeClient(String clientId) {
        clientMap.remove(clientId);
        System.out.println("⬅️ 클라이언트 연결 해제: " + clientId + " (현재 접속 수: " + clientMap.size() + ")");
    }
}