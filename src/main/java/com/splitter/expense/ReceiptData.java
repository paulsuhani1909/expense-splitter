package com.splitter.expense;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** The raw file bytes (a plain bytea column, deliberately not a Postgres large object). */
@Entity
@Table(name = "receipt_data")
public class ReceiptData {

    @Id
    @Column(name = "receipt_id")
    private Long receiptId;

    @Column(name = "data", nullable = false)
    private byte[] data;

    protected ReceiptData() {
    }

    public ReceiptData(Long receiptId, byte[] data) {
        this.receiptId = receiptId;
        this.data = data;
    }

    public Long getReceiptId() { return receiptId; }
    public byte[] getData() { return data; }
    public void setData(byte[] data) { this.data = data; }
}
