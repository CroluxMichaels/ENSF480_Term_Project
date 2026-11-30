package Business;

public class Route {
    private String origin;
    private String destination;

    @Override
    public String toString() {
        return origin + " to " + destination;
    }

    public String getOrigin() {
        return origin;
    }

    public String getDestination() {
        return destination;
    }

    public Route(String origin, String destination){
        this.origin = origin;
        this.destination = destination;
    }
}