package Business;

public interface PaymentStrategy {
    String label();
    String requiredPrefix();

    default boolean approve(Payment payment) {
        return payment.getCardNumber().startsWith(requiredPrefix()) && payment.mainChecker();
    }

    final class CreditCard implements PaymentStrategy {
        public String label() { return "Credit Card"; }
        public String requiredPrefix() { return "4"; }
    }

    final class DebitCard implements PaymentStrategy {
        public String label() { return "Debit / Visa"; }
        public String requiredPrefix() { return "1"; }
    }
}



