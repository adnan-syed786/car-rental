package com.rental;

import com.rental.console.ConsoleApp;
import com.rental.console.Input.EndInput;
import java.util.Locale;

public final class Main {
    public static void main(String[] args) {
        Locale.setDefault(Locale.ROOT);
        try {
            new ConsoleApp().run();
        } catch (EndInput e) {
            System.out.println("\nGoodbye.");
        } catch (IllegalStateException e) {
            System.err.println(e.getMessage());
        }
    }
}
