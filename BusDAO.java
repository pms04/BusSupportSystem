package application;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class BusDAO {
    // 💡 DB 포트는 3306을 유지 (MySQL 서버 포트)
    private static final String DB_URL = "jdbc:mysql://localhost:3306/bus_sim"; 
    private static final String USER = "root";       
    // 🚨 본인의 MySQL 비밀번호로 변경하세요
    private static final String PASS = "rootroot"; 

    private Connection getConnection() throws SQLException {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            System.err.println("❌ MySQL JDBC 드라이버를 찾을 수 없습니다. JAR 파일 경로를 확인하세요.");
            throw new SQLException("JDBC Driver not found.", e);
        }
        return DriverManager.getConnection(DB_URL, USER, PASS);
    }

    public boolean checkUserCredentials(String userId, String password) {
        String sql = "SELECT user_type FROM Users WHERE user_id = ? AND password = ?";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            
            pstmt.setString(1, userId);
            pstmt.setString(2, password);
            
            ResultSet rs = pstmt.executeQuery();
            return rs.next();
            
        } catch (SQLException e) {
            System.err.println("❌ DB 인증 오류: " + e.getMessage());
            return false;
        }
    }
    
    // 💡 추가된 부분: 신규 사용자를 Users 테이블에 등록합니다.
    public boolean registerUser(String userId, String password, String userType) throws SQLException {
        // 1. ID 중복 확인
        if (isUserIdTaken(userId)) {
            return false; 
        }
        
        // 2. 사용자 등록
        String sql = "INSERT INTO Users (user_id, password, user_type) VALUES (?, ?, ?)";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            
            pstmt.setString(1, userId);
            pstmt.setString(2, password);
            pstmt.setString(3, userType);
            
            int rowsAffected = pstmt.executeUpdate();
            return rowsAffected > 0;
            
        } catch (SQLException e) {
            // 다른 DB 오류(예: 연결 끊김) 발생 시 예외를 던짐
            throw e;
        }
    }

    // 💡 추가된 부분: ID 중복 확인용 헬퍼 메서드
    private boolean isUserIdTaken(String userId) throws SQLException {
        String sql = "SELECT user_id FROM Users WHERE user_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, userId);
            ResultSet rs = pstmt.executeQuery();
            return rs.next(); // 결과가 있으면 중복 (true)
        }
    }

    // 💡 추가된 부분: DRIVER 등록 시 BusRoutes 테이블에 기본 정보를 추가합니다.
    public void registerBusRoute(String routeId, String driverId) throws SQLException {
        // route_id와 driver_id를 등록하고, current_stop_id는 0으로 초기화
        String sql = "INSERT INTO BusRoutes (route_id, driver_id, current_stop_id) VALUES (?, ?, ?)";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            
            pstmt.setString(1, routeId);
            pstmt.setString(2, driverId);
            pstmt.setInt(3, 0); // 초기 정류장 ID 0
            
            pstmt.executeUpdate();
            System.out.println("✅ DB 저장 완료: " + routeId + " 노선 정보 등록.");
        }
    }

    public void saveReservation(Reservation reservation) throws SQLException {
        // 임시로 노선 ID를 7000으로 고정 (BusClientApp.java와 동일)
        String routeId = "7000"; 
        String sql = "INSERT INTO Reservations (user_id, route_id, off_stop_id, status) VALUES (?, ?, ?, ?)";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            
            pstmt.setString(1, reservation.getUserId());
            pstmt.setString(2, routeId); 
            pstmt.setInt(3, reservation.getOffStopId());
            pstmt.setString(4, reservation.getStatus());
            
            pstmt.executeUpdate();
            System.out.println("✅ DB 저장 완료: " + reservation.getUserId() + "의 하차 예약.");
        }
    }
    
    public void updateBusLocation(String busId, int currentStop, int nextStop) throws SQLException {
        String sql = "UPDATE BusRoutes SET current_stop_id = ? WHERE route_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            
            pstmt.setInt(1, currentStop); 
            pstmt.setString(2, busId);
            
            pstmt.executeUpdate();
        }
    }

    // 하차 임박 승객 목록 조회 (중복 제거)
    public List<String> getPassengersToAlert(String routeId, int nextStopId) {
        List<String> passengerIds = new ArrayList<>();
        // DISTINCT 사용하여 중복 예약자 알림 제거
        String sql = "SELECT DISTINCT user_id FROM Reservations WHERE route_id = ? AND off_stop_id = ? AND status = 'PENDING'";
        
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            
            pstmt.setString(1, routeId);
            pstmt.setInt(2, nextStopId);
            
            ResultSet rs = pstmt.executeQuery();
            while (rs.next()) {
                passengerIds.add(rs.getString("user_id"));
            }
        } catch (SQLException e) {
            System.err.println("❌ DB 조회 오류 (하차 임박): " + e.getMessage());
        }
        return passengerIds;
    }
}