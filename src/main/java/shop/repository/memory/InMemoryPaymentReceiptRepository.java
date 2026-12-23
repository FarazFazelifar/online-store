package shop.repository.memory;

import java.util.HashSet;
import java.util.Set;
import shop.repository.PaymentReceiptRepository;

public final class InMemoryPaymentReceiptRepository implements PaymentReceiptRepository {
    private final Set<String> usedReferences = new HashSet<>();

    @Override
    public boolean markReferenceUsed(String reference) {
        return usedReferences.add(reference);
    }
}
