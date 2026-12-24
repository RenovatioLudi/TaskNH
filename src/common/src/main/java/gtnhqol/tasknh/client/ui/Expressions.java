package gtnhqol.tasknh.client.ui;

/**
 * The expressions ModularUI2's number fields accept, as far as a count needs them: + - * / ^ %, brackets and the SI
 * letters k, M, G, T and m, whose case matters.
 */
public final class Expressions {

    private final String s;
    private int at;

    private Expressions(String s) {
        this.s = s;
    }

    /** The value of the text, or {@code fallback} when it is empty or not an expression. */
    public static double evaluate(String text, double fallback) {
        Expressions e = new Expressions(text.replace(" ", ""));
        if (e.s.isEmpty()) return fallback;
        try {
            double result = e.sum();
            return e.at == e.s.length() && !Double.isNaN(result) ? result : fallback;
        } catch (RuntimeException | StackOverflowError error) {
            return fallback;
        }
    }

    private boolean take(char c) {
        if (at >= s.length() || s.charAt(at) != c) return false;
        at++;
        return true;
    }

    private double sum() {
        double value = product();
        while (true) {
            if (take('+')) value += product();
            else if (take('-')) value -= product();
            else return value;
        }
    }

    private double product() {
        double value = signed();
        while (true) {
            if (take('*')) value *= signed();
            else if (take('/')) value /= signed();
            else return value;
        }
    }

    private double signed() {
        return take('-') ? -signed() : power();
    }

    private double power() {
        double value = postfix();
        return take('^') ? Math.pow(value, signed()) : value;
    }

    private double postfix() {
        double value = atom();
        while (at < s.length()) {
            int suffix = "kMGTm".indexOf(s.charAt(at));
            if (suffix >= 0) value *= new double[] {1e3, 1e6, 1e9, 1e12, 1e-3}[suffix];
            else if (s.charAt(at) == '%') value /= 100;
            else break;
            at++;
        }
        return value;
    }

    private double atom() {
        if (take('(')) {
            double inner = sum();
            if (!take(')')) throw new IllegalArgumentException();
            return inner;
        }
        int start = at;
        while (at < s.length() && (Character.isDigit(s.charAt(at)) || s.charAt(at) == '.')) at++;
        return Double.parseDouble(s.substring(start, at));
    }
}
