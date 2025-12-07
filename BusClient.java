package application;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.Scanner;

public class BusClient {
    private static final String SERVER_IP = "127.0.0.1";
    private static final int PORT = 9999; 

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        
        System.out.println("유형을 입력하세요 (PASSENGER / DRIVER):");
        String type = scanner.nextLine().toUpperCase();
        
        System.out.println("ID를 입력하세요 (예: userA 또는 driver7000):");
        String clientId = scanner.nextLine();
        
        System.out.println("비밀번호를 입력하세요 (예: 1234):");
        String password = scanner.nextLine();

        String busId = (type.equals("DRIVER") ? clientId.replace("driver", "") : "7000"); 

        try (Socket socket = new Socket(SERVER_IP, PORT);
             PrintWriter out = new PrintWriter(socket.getOutputStream(), true);
             BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()))) {

            // 1. 초기 메시지 전송
            String initialMsg = "INITIAL|TYPE:" + type + "|ID:" + clientId + "|PW:" + password + "|BUS_ID:" + busId;
            out.println(initialMsg);
            
            // 2. 서버의 첫 번째 응답(로그인 결과) 확인
            String loginResult = in.readLine();
            System.out.println("<<< 🔓 로그인 결과: " + loginResult + " >>>");

            if (loginResult != null && loginResult.startsWith("LOGIN_SUCCESS")) {
                // 로그인 성공 시에만 리스너 스레드 시작
                System.out.println("✅ 로그인 성공. 명령 전송 가능합니다.");
                new Thread(new ServerListener(in)).start();

                System.out.println("\n--- 명령 입력 (quit으로 종료) ---");
                System.out.println("--- 예시 ---");
                System.out.println("PASSENGER: [CMD:RESERVE]|OFF_STOP:20 또는 [CMD:STOP_REQ]");
                System.out.println("DRIVER: [CMD:BUS_LOC]|CURR_STOP:10|NEXT_STOP:11");
                System.out.println("-----------");
                
                String userInput;
                while (true) {
                    userInput = scanner.nextLine();
                    if (userInput.equalsIgnoreCase("quit")) break;
                    out.println(userInput);
                }
            } else {
                System.err.println("❌ 로그인 실패. 프로그램을 종료합니다.");
            }

        } catch (IOException e) {
            System.err.println("❌ 클라이언트 연결 오류: " + e.getMessage());
        } finally {
            scanner.close();
        }
    }
}

class ServerListener implements Runnable {
    private BufferedReader in;

    public ServerListener(BufferedReader in) {
        this.in = in;
    }

    @Override
    public void run() {
        try {
            String serverMessage;
            while ((serverMessage = in.readLine()) != null) {
                System.out.println("\n<<< 📣 서버 푸시 수신: " + serverMessage + " >>>");
            }
        } catch (IOException e) {
            System.out.println("⚠️ 서버 연결이 끊어졌습니다.");
        }
    }
}