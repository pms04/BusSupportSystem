package application;

import java.io.Serializable;

public class Reservation implements Serializable {
    private static final long serialVersionUID = 1L; 
    
    private String userId;
    private String routeId;
    private int offStopId;
    private String status; 

    public Reservation(String userId, String routeId, int offStopId) {
        this.userId = userId;
        this.routeId = routeId;
        this.offStopId = offStopId;
        this.status = "PENDING";
    }
    
    public String getUserId() { return userId; }
    public String getRouteId() { return routeId; }
    public int getOffStopId() { return offStopId; }
    public String getStatus() { return status; }
}