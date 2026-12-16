package com.foodspot.payments;

public enum PaymentMethod {
    GPAY_UPI("Google Pay (UPI)", true),
    PHONEPE_UPI("PhonePe (UPI)", true),
    PAYTM_UPI("Paytm (UPI)", true),
    UPI_OTHER("Other UPI App", true),
    CARD_NETBANKING("Cards / NetBanking", true),
    PAY_ON_ARRIVAL("Pay After Arriving", false);

    private final String label;
    private final boolean onlineMethod;

    PaymentMethod(String label, boolean onlineMethod) {
        this.label = label;
        this.onlineMethod = onlineMethod;
    }

    public String getLabel() {
        return label;
    }

    public boolean isOnlineMethod() {
        return onlineMethod;
    }
}
