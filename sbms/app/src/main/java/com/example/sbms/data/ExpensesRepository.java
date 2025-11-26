package com.example.sbms.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.sbms.model.ExpenseRecord;

import java.util.ArrayList;
import java.util.List;

public class ExpensesRepository {

    private final DatabaseHelper dbHelper;

    public ExpensesRepository(Context context) {
        this.dbHelper = DatabaseHelper.getInstance(context);
    }

    // Add a new expense
    public long addExpense(ExpenseRecord expense) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();

        values.put(DatabaseHelper.COLUMN_BUSINESS_ID, expense.businessId);
        values.put(DatabaseHelper.COLUMN_DESCRIPTION, expense.description);
        values.put(DatabaseHelper.COLUMN_AMOUNT_KES, expense.amountKes);
        values.put(DatabaseHelper.COLUMN_CATEGORY, expense.category);
        values.put(DatabaseHelper.COLUMN_TIMESTAMP, expense.timestampMillis);

        long id = db.insert(DatabaseHelper.TABLE_EXPENSES, null, values);
        return id;
    }

    // Get all expenses for a business
    public List<ExpenseRecord> getForBusiness(long businessId) {
        List<ExpenseRecord> expenses = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();

        Cursor cursor = db.query(
                DatabaseHelper.TABLE_EXPENSES,
                null,
                DatabaseHelper.COLUMN_BUSINESS_ID + " = ?",
                new String[]{String.valueOf(businessId)},
                null, null,
                DatabaseHelper.COLUMN_TIMESTAMP + " DESC"
        );

        if (cursor.moveToFirst()) {
            do {
                expenses.add(cursorToExpenseRecord(cursor));
            } while (cursor.moveToNext());
        }

        cursor.close();
        return expenses;
    }

    // Get expenses for a business on a specific day
    public List<ExpenseRecord> getForBusinessOnDay(long businessId, long startMillis, long endMillis) {
        List<ExpenseRecord> expenses = new ArrayList<>();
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
                DatabaseHelper.TABLE_EXPENSES,
                null,
                selection,
                selectionArgs,
                null, null,
                DatabaseHelper.COLUMN_TIMESTAMP + " DESC"
        );

        if (cursor.moveToFirst()) {
            do {
                expenses.add(cursorToExpenseRecord(cursor));
            } while (cursor.moveToNext());
        }

        cursor.close();
        return expenses;
    }

    // Delete an expense
    public void deleteExpense(long id) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.delete(DatabaseHelper.TABLE_EXPENSES,
                DatabaseHelper.COLUMN_ID + " = ?",
                new String[]{String.valueOf(id)});
    }

    // Helper method to convert cursor to ExpenseRecord
    private ExpenseRecord cursorToExpenseRecord(Cursor cursor) {
        ExpenseRecord expense = new ExpenseRecord();

        expense.id = cursor.getLong(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_ID));
        expense.businessId = cursor.getLong(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_BUSINESS_ID));
        expense.description = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_DESCRIPTION));
        expense.amountKes = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_AMOUNT_KES));
        expense.category = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_CATEGORY));
        expense.timestampMillis = cursor.getLong(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_TIMESTAMP));

        return expense;
    }
}