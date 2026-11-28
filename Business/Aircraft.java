package Business;

public class Aircraft {
    private String tailNumber;
    private String modelName;

    public String getTailNumber() {
        return tailNumber;
    }

    public String getModelName() {
        return modelName;
    }

    public Aircraft(String tailNumber, String modelName){
        this.tailNumber = tailNumber;
        this.modelName = modelName;
    }
}
