package com.rental.console;

import com.rental.dao.CarDAO;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.Scanner;

public final class Input {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd-MM-uuuu").withResolverStyle(ResolverStyle.STRICT);
    private final Scanner in = new Scanner(System.in);

    public String line(String prompt) {
        System.out.print(prompt);
        if (!in.hasNextLine()) {
            throw new EndInput();
        }
        return in.nextLine().trim();
    }

    public String text(String prompt, int max) {
        while (true) {
            String s = line(prompt);
            if (!s.isBlank() && s.length() <= max && s.chars().noneMatch(Character::isISOControl)) {
                return s;
            }
            System.out.println("Enter 1-" + max + " characters without control characters.");
        }
    }

    public int id(String prompt) {
        return number(prompt, 1, Integer.MAX_VALUE);
    }

    public int number(String prompt, int min, int max) {
        while (true) {
            try {
                int n = Integer.parseInt(line(prompt));
                if (n >= min && n <= max) {
                    return n;
                }
            } catch (NumberFormatException ignored) {
            }
            System.out.println("Enter a whole number from " + min + " to " + max + ".");
        }
    }

    public BigDecimal money(String prompt, boolean optional) {
        while (true) {
            String s = line(prompt);
            if (optional && s.isEmpty()) {
                return null;
            }
            try {
                if (!s.matches("[0-9]+(\\.[0-9]{1,2})?")) {
                    throw new IllegalArgumentException();
                }
                var n = new BigDecimal(s);
                CarDAO.checkPrice(n);
                return n.setScale(2);
            } catch (IllegalArgumentException e) {
                System.out.println("Enter 0.01-9,999,999.99 with up to two decimals.");
            }
        }
    }

    public LocalDate date(String prompt) {
        System.out.println("Date format: dd-MM-yyyy (today: " + formatDate(LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"))) + ")");
        while (true) {
            String s = line(prompt);
            try {
                if (!s.matches("[0-9]{2}-[0-9]{2}-[0-9]{4}")) {
                    throw new IllegalArgumentException();
                }
                LocalDate date = LocalDate.parse(s, DATE);
                if (date.getYear() < 1900 || date.getYear() > 2100) {
                    throw new IllegalArgumentException();
                }
                return date;
            } catch (DateTimeParseException | IllegalArgumentException e) {
                System.out.println("Enter a real date as dd-MM-yyyy, for example 07-12-2026 (years 1900-2100).");
            }
        }
    }

    public static String formatDate(LocalDate date) {
        return date == null ? "-" : DATE.format(date);
    }

    public <E extends Enum<E>> E pick(String label, Class<E> type, boolean optional) {
        E[] vals = type.getEnumConstants();
        System.out.println(label + ":");
        if (optional) {
            System.out.print("0 Any   ");
        }
        for (int i = 0; i < vals.length; i++) {
            System.out.print((i + 1) + " " + vals[i] + "   ");
        }
        System.out.println();
        int n = number("Choose: ", optional ? 0 : 1, vals.length);
        return n == 0 ? null : vals[n - 1];
    }

    public String password(String prompt) {
        if (System.console() == null) {
            System.out.println("This IDE console displays password input. Use a terminal for hidden entry.");
            return line(prompt);
        }
        char[] chars = System.console().readPassword("%s", prompt);
        if (chars == null) throw new EndInput();
        String pass = new String(chars);
        Arrays.fill(chars, '\0');
        return pass;
    }

    public static final class EndInput extends RuntimeException { }
}
