package com.example.sbms.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.sbms.model.SaleRecord;

import java.util.ArrayList;
import java.util.List;

public class SalesRepository {

    private final DatabaseHelper dbHelper;

    public SalesRepository(Context context) {
        this.dbHelper = DatabaseHelper.getInstance(context);
    }

    // Add a new sale
    public long addSale(SaleRecord sale) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();

        values.put(DatabaseHelper.COLUMN_SALE_ID, sale.getId());
        values.put(DatabaseHelper.COLUMN_BUSINESS_ID, sale.getBusinessId());
        values.put(DatabaseHelper.COLUMN_PRODUCT_ID, sale.getProductId());
        values.put(DatabaseHelper.COLUMN_PRODUCT_NAME, sale.productName);
        values.put(DatabaseHelper.COLUMN_CUSTOMER_NAME, sale.getCustomerName());
        values.put(DatabaseHelper.COLUMN_QUANTITY, sale.getQuantity());
        values.put(DatabaseHelper.COLUMN_AMOUNT_PAID, sale.getAmountPaidKes());
        values.put(DatabaseHelper.COLUMN_CATEGORY, sale.getCategory());
        values.put(DatabaseHelper.COLUMN_TIMESTAMP, sale.getTimestampMillis());
        values.put(DatabaseHelper.COLUMN_RECEIPT_URI, sale.getReceiptUriString());
        values.put(DatabaseHelper.COLUMN_PAYMENT_METHOD, sale.getPaymentMethod());
        values.put(DatabaseHelper.COLUMN_PAID, sale.paid ? 1 : 0);

        long id = db.insert(DatabaseHelper.TABLE_SALES, null, values);
        return id;
    }

    // Update an existing sale
    public int updateSale(SaleRecord sale) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();

        values.put(DatabaseHelper.COLUMN_SALE_ID, sale.getId());
        values.put(DatabaseHelper.COLUMN_BUSINESS_ID, sale.getBusinessId());
        values.put(DatabaseHelper.COLUMN_PRODUCT_ID, sale.getProductId());
        values.put(DatabaseHelper.COLUMN_PRODUCT_NAME, sale.productName);
        values.put(DatabaseHelper.COLUMN_CUSTOMER_NAME, sale.getCustomerName());
        values.put(DatabaseHelper.COLUMN_QUANTITY, sale.getQuantity());
        values.put(DatabaseHelper.COLUMN_AMOUNT_PAID, sale.getAmountPaidKes());
        values.put(DatabaseHelper.COLUMN_CATEGORY, sale.getCategory());
        values.put(DatabaseHelper.COLUMN_TIMESTAMP, sale.getTimestampMillis());
        values.put(DatabaseHelper.COLUMN_RECEIPT_URI, sale.getReceiptUriString());
        values.put(DatabaseHelper.COLUMN_PAYMENT_METHOD, sale.getPaymentMethod());
        values.put(DatabaseHelper.COLUMN_PAID, sale.paid ? 1 : 0);

        int rows = db.update(DatabaseHelper.TABLE_SALES, values,
                DatabaseHelper.COLUMN_ID + " = ?",
                new String[]{String.valueOf(sale.getId())});
        return rows;
    }

    // Get all sales for a business
    public List<SaleRecord> getSalesForBusiness(long businessId) {
        List<SaleRecord> sales = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();

        Cursor cursor = db.query(
                DatabaseHelper.TABLE_SALES,
                null,
                DatabaseHelper.COLUMN_BUSINESS_ID + " = ?",
                new String[]{String.valueOf(businessId)},
                null, null,
                DatabaseHelper.COLUMN_TIMESTAMP + " DESC"
        );

        if (cursor.moveToFirst()) {
            do {
                sales.add(cursorToSaleRecord(cursor));
            } while (cursor.moveToNext());
        }

        cursor.close();
        return sales;
    }

    // Get sales for a business on a specific day
    public List<SaleRecord> getSalesForBusinessOnDay(long businessId, long startMillis, long endMillis) {
        List<SaleRecord> sales = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();

        String selection = DatabaseHelper.COLUMN_BUSINESS_ID + " = ? AND " +
                DatabaseHelper.COLUMN_TIMESTAMP + " >= ? AND " +
                DatabaseHelper.COLUMN_TIMESTAMP + " < ?";

        String[] selectionArgs = {
                String.valueOf(businessId),
                String.valueOf(startMillis),
                String.valueOf(endMillis)
        };

        Cursor cursor = db.query(
                DatabaseHelper.TABLE_SALES,
                null,
                selection,
                selectionArgs,
                null, null,
                DatabaseHelper.COLUMN_TIMESTAMP + " DESC"
        );

        if (cursor.moveToFirst()) {
            do {
                sales.add(cursorToSaleRecord(cursor));
            } while (cursor.moveToNext());
        }

        cursor.close();
        return sales;
    }

    // Delete a sale by local ID
    public void deleteSale(long localId) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.delete(DatabaseHelper.TABLE_SALES,
                DatabaseHelper.COLUMN_ID + " = ?",
                new String[]{String.valueOf(localId)});
    }

    // Helper method to convert cursor to SaleRecord
    private SaleRecord cursorToSaleRecord(Cursor cursor) {
        SaleRecord sale = new SaleRecord();

        sale.setId(cursor.getLong(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_ID)));
        sale.setId(cursor.getLong(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_SALE_ID)));
        sale.setBusinessId(cursor.getLong(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_BUSINESS_ID)));

        int productIdIndex = cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_PRODUCT_ID);
        if (!cursor.isNull(productIdIndex)) {
            sale.setProductId(cursor.getLong(productIdIndex));
        }

        sale.productName = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_PRODUCT_NAME));
        sale.setCustomerName(cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_CUSTOMER_NAME)));
        sale.setQuantity(cursor.getInt(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_QUANTITY)));
        sale.setAmountPaidKes(cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_AMOUNT_PAID)));
        sale.setCategory(cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_CATEGORY)));
        sale.setTimestampMillis(cursor.getLong(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_TIMESTAMP)));
        sale.setReceiptUriString(cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_RECEIPT_URI)));
        sale.setPaymentMethod(cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_PAYMENT_METHOD)));
        sale.paid = cursor.getInt(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_PAID)) == 1;

        return sale;
    }
}