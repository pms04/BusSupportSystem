package application;

import java.io.IOException;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

public class BusClientApp extends Application {
    
    private Stage primaryStage;

    @Override
    public void start(Stage primaryStage) {
        this.primaryStage = primaryStage;
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("LoginView.fxml"));
            VBox root = loader.load();
            
            LoginController controller = loader.getController();
            controller.setApp(this);

            Scene scene = new Scene(root);
            primaryStage.setScene(scene);
            primaryStage.setTitle("버스 시뮬레이터 - 로그인");
            primaryStage.show();
        } catch(Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * 💡 수정 완료: ClientConnector 인스턴스를 인수로 받아 메인 컨트롤러에 전달합니다.
     */
    public void showMainScreen(String type, String clientId, String busId, ClientConnector connector) {
        try {
            FXMLLoader loader;
            String title;

            if ("DRIVER".equals(type)) {
                loader = new FXMLLoader(getClass().getResource("DriverView.fxml"));
                title = "운전자용 클라이언트 - 버스 " + busId;
                
                primaryStage.hide(); 
                Stage driverStage = new Stage();
                Scene scene = new Scene(loader.load());
                driverStage.setScene(scene);
                driverStage.setTitle(title);
                driverStage.show();

                DriverController controller = loader.getController();
                // 💡 ClientConnector 전달
                controller.initData(clientId, busId, connector, driverStage);

            } else { // PASSENGER
                loader = new FXMLLoader(getClass().getResource("PassengerView.fxml"));
                title = "승객용 클라이언트 - " + clientId;
                
                primaryStage.hide();
                Stage passengerStage = new Stage();
                Scene scene = new Scene(loader.load());
                passengerStage.setScene(scene);
                passengerStage.setTitle(title);
                passengerStage.show();

                PassengerController controller = loader.getController();
                // 💡 ClientConnector 전달
                controller.initData(clientId, busId, connector, passengerStage);
            }
            
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}