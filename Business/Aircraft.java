package Business;

public class Aircraft {
    private String tailNumber;
    private String carrierCode;
    private String modelName;

    public String getTailNumber() {
        return tailNumber;
    }

    public String getCarrierCode() {
        return carrierCode;
    }

    public String getModelName() {
        return modelName;
    }

    public Aircraft(String tailNumber, String carrierCode,String modelName){

        this.tailNumber = tailNumber;
        this.carrierCode = carrierCode;
        this.modelName = modelName;
    }
}