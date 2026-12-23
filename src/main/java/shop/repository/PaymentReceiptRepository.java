package shop.repository;

public interface PaymentReceiptRepository {
    boolean markReferenceUsed(String reference);
}
