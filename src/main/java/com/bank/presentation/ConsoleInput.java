package com.bank.presentation;

import java.math.BigDecimal;
import java.util.Scanner;

/**
 * Thin wrapper around {@link Scanner} that keeps re-prompting on invalid
 * input instead of letting the console app crash on a bad parse. This is
 * the only place raw console text gets parsed into typed values.
 */
public class ConsoleInput {

    private final Scanner scanner;

    public ConsoleInput(Scanner scanner) {
        this.scanner = scanner;
    }

    public String readLine(String prompt) {
        System.out.print(prompt);
        return scanner.nextLine().trim();
    }

    public String readNonEmptyLine(String prompt) {
        while (true) {
            String value = readLine(prompt);
            if (!value.isEmpty()) {
                return value;
            }
            System.out.println("This field cannot be empty. Please try again.");
        }
    }

    public BigDecimal readAmount(String prompt) {
        while (true) {
            String raw = readLine(prompt);
            try {
                BigDecimal amount = new BigDecimal(raw);
                if (amount.compareTo(BigDecimal.ZERO) <= 0) {
                    System.out.println("Amount must be greater than zero.");
                    continue;
                }
                return amount.setScale(2, java.math.RoundingMode.HALF_UP);
            } catch (NumberFormatException e) {
                System.out.println("Please enter a valid number (e.g. 150.00).");
            }
        }
    }

    public int readMenuChoice(String prompt, int min, int max) {
        while (true) {
            String raw = readLine(prompt);
            try {
                int choice = Integer.parseInt(raw);
                if (choice >= min && choice <= max) {
                    return choice;
                }
                System.out.println("Please enter a number between " + min + " and " + max + ".");
            } catch (NumberFormatException e) {
                System.out.println("Please enter a valid number.");
            }
        }
    }
}
