package com.example.sbms.data;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "sbms.db";
    private static final int DATABASE_VERSION = 3;

    // Singleton instance
    private static DatabaseHelper instance;

    // Sales table
    public static final String TABLE_SALES = "sales";
    public static final String COLUMN_ID = "_id";
    public static final String COLUMN_SALE_ID = "sale_id";
    public static final String COLUMN_BUSINESS_ID = "business_id";
    public static final String COLUMN_PRODUCT_ID = "product_id";
    public static final String COLUMN_PRODUCT_NAME = "product_name";
    public static final String COLUMN_CUSTOMER_NAME = "customer_name";
    public static final String COLUMN_QUANTITY = "quantity";
    public static final String COLUMN_AMOUNT_PAID = "amount_paid_kes";
    public static final String COLUMN_CATEGORY = "category";
    public static final String COLUMN_TIMESTAMP = "timestamp_millis";
    public static final String COLUMN_RECEIPT_URI = "receipt_uri_string";
    public static final String COLUMN_PAYMENT_METHOD = "payment_method";
    public static final String COLUMN_PAID = "paid";

    // Expenses table
    public static final String TABLE_EXPENSES = "expenses";
    public static final String COLUMN_DESCRIPTION = "description";
    public static final String COLUMN_AMOUNT_KES = "amount_kes";

    // Singleton getter
    public static synchronized DatabaseHelper getInstance(Context context) {
        if (instance == null) {
            instance = new DatabaseHelper(context.getApplicationContext());
        }
        return instance;
    }

    private DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        // Create sales table
        String CREATE_SALES_TABLE = "CREATE TABLE " + TABLE_SALES + " (" +
                COLUMN_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COLUMN_SALE_ID + " INTEGER, " +
                COLUMN_BUSINESS_ID + " INTEGER NOT NULL, " +
                COLUMN_PRODUCT_ID + " INTEGER, " +
                COLUMN_PRODUCT_NAME + " TEXT, " +
                COLUMN_CUSTOMER_NAME + " TEXT, " +
                COLUMN_QUANTITY + " INTEGER NOT NULL, " +
                COLUMN_AMOUNT_PAID + " TEXT NOT NULL, " +
                COLUMN_CATEGORY + " TEXT, " +
                COLUMN_TIMESTAMP + " INTEGER NOT NULL, " +
                COLUMN_RECEIPT_URI + " TEXT, " +
                COLUMN_PAYMENT_METHOD + " TEXT, " +
                COLUMN_PAID + " INTEGER DEFAULT 1" +
                ")";
        db.execSQL(CREATE_SALES_TABLE);
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_business_timestamp ON " + TABLE_SALES +
                "(" + COLUMN_BUSINESS_ID + ", " + COLUMN_TIMESTAMP + ")");

        // Create expenses table
        String CREATE_EXPENSES_TABLE = "CREATE TABLE " + TABLE_EXPENSES + " (" +
                COLUMN_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COLUMN_BUSINESS_ID + " INTEGER NOT NULL, " +
                COLUMN_DESCRIPTION + " TEXT, " +
                COLUMN_AMOUNT_KES + " TEXT NOT NULL, " +
                COLUMN_CATEGORY + " TEXT, " +
                COLUMN_TIMESTAMP + " INTEGER NOT NULL" +
                ")";
        db.execSQL(CREATE_EXPENSES_TABLE);
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_exp_business_timestamp ON " + TABLE_EXPENSES +
                "(" + COLUMN_BUSINESS_ID + ", " + COLUMN_TIMESTAMP + ")");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            // Add payment_method and paid columns if upgrading from version 1
            db.execSQL("ALTER TABLE " + TABLE_SALES + " ADD COLUMN " +
                    COLUMN_PAYMENT_METHOD + " TEXT");
            db.execSQL("ALTER TABLE " + TABLE_SALES + " ADD COLUMN " +
                    COLUMN_PAID + " INTEGER DEFAULT 1");
        }

        if (oldVersion < 3) {
            // Add expenses table for existing installations
            String CREATE_EXPENSES_TABLE = "CREATE TABLE IF NOT EXISTS " + TABLE_EXPENSES + " (" +
                    COLUMN_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    COLUMN_BUSINESS_ID + " INTEGER NOT NULL, " +
                    COLUMN_DESCRIPTION + " TEXT, " +
                    COLUMN_AMOUNT_KES + " TEXT NOT NULL, " +
                    COLUMN_CATEGORY + " TEXT, " +
                    COLUMN_TIMESTAMP + " INTEGER NOT NULL" +
                    ")";
            db.execSQL(CREATE_EXPENSES_TABLE);
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_exp_business_timestamp ON " + TABLE_EXPENSES +
                    "(" + COLUMN_BUSINESS_ID + ", " + COLUMN_TIMESTAMP + ")");
        }
    }
}