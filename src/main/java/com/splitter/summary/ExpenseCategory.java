package com.splitter.summary;

import java.util.regex.Pattern;

/**
 * Guesses a spending category from an expense description, using the same keywords as the app's emoji icons.
 * Order matters: the first match wins ("light bill" is Electricity, not Entertainment).
 */
public enum ExpenseCategory {
    GROCERIES("Groceries", "grocer|vegetable|fruit|milk|egg|bread|kirana|bigbasket|blinkit|zepto"),
    FOOD("Food and drink", "pizza|burger|dinner|lunch|breakfast|food|swiggy|zomato|biryani|snack|cafe|chai|coffee"),
    RENT("Rent", "rent|flat|house|deposit"),
    INTERNET("Internet and phone", "wifi|wi-fi|internet|broadband|recharge|jio|airtel"),
    ELECTRICITY("Electricity", "electric|power|bijli|light bill"),
    WATER("Water", "water|tanker"),
    COOKING("Cooking gas and oil", "gas|cylinder|lpg|oil|cooking"),
    TRANSPORT("Transport", "uber|ola|cab|auto|taxi|metro|bus|petrol|fuel"),
    ENTERTAINMENT("Entertainment", "movie|netflix|prime|hotstar|spotify|party|game"),
    CLEANING("Cleaning", "clean|maid|soap|detergent|broom"),
    TRAVEL("Travel", "trip|travel|flight|train|hotel"),
    HEALTH("Health", "medicine|doctor|pharmacy|health"),
    OTHER("Other", null);

    private final String label;
    private final Pattern pattern;

    ExpenseCategory(String label, String keywords) {
        this.label = label;
        this.pattern = keywords == null ? null : Pattern.compile(keywords, Pattern.CASE_INSENSITIVE);
    }

    public String label() {
        return label;
    }

    public static ExpenseCategory of(String description) {
        if (description != null) {
            for (ExpenseCategory c : values()) {
                if (c.pattern != null && c.pattern.matcher(description).find()) {
                    return c;
                }
            }
        }
        return OTHER;
    }
}
