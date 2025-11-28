package com.groupx.film_server.enums;

// loại giao dịch
public enum TransactionType {
    TOPUP,               // nạp tiền vào ví
    SUBSCRIPTION_PURCHASE, // mua hoặc gia hạn gói
    REFUND               // hoàn tiền
}
