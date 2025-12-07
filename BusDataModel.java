package application;

import java.io.Serializable;

// 💡 완성: Serializable 구현 및 멤버 변수 추가
public class BusDataModel implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String busId;
    private int currentStopId;
    private int nextStopId;
    
    public BusDataModel() {} // 필요에 따라 기본 생성자 추가
    
    public BusDataModel(String busId, int currentStopId, int nextStopId) {
        this.busId = busId;
        this.currentStopId = currentStopId;
        this.nextStopId = nextStopId;
    }
    
    public String getBusId() { return busId; }
    public int getCurrentStopId() { return currentStopId; }
    public int getNextStopId() { return nextStopId; }
}