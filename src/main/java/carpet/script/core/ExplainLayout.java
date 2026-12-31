package carpet.script.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lays out tokens from {@link Expression#explain} in lines, the way {@code /script explain} shows them: a line starts at
 * the first token of each source line that still has tokens to show, indented like that source line, and the tokens
 * that follow are shown on it.
 */
public final class ExplainLayout
{
    public interface Printer
    {
        /**
         * Starts a new line, for tokens of the source line {@code lineno} (0-based), which is indented by {@code indent}
         */
        void startLine(int lineno, int indent);

        void token(Token token);
    }

    private ExplainLayout()
    {
    }

    /**
     * @return the last source line (0-based) that the tokens come from, e.g. to align line numbers, or -1 if there are none
     */
    public static int lastLine(List<Token> tokens)
    {
        return tokens.stream().mapToInt(token -> token.lineno).max().orElse(-1);
    }

    public static void print(List<Token> tokens, Printer printer)
    {
        Map<Integer, Integer> indents = new HashMap<>();
        for (Token token : tokens)
        {
            indents.put(token.lineno, Math.min(indents.getOrDefault(token.lineno, token.linepos), token.linepos));
        }
        List<Integer> lines = new ArrayList<>(indents.keySet());
        Collections.sort(lines);
        Deque<Integer> pendingLines = new ArrayDeque<>(lines);
        for (int i = 0; i < tokens.size(); i++)
        {
            Token token = tokens.get(i);
            if (!pendingLines.isEmpty() && token.lineno == pendingLines.peekFirst())
            {
                pendingLines.pollFirst();
                // skip lines that have no more tokens to show
                outer:
                while (!pendingLines.isEmpty())
                {
                    int next = pendingLines.peekFirst();
                    for (int j = i + 1; j < tokens.size(); j++)
                    {
                        if (tokens.get(j).lineno == next)
                        {
                            break outer;
                        }
                    }
                    pendingLines.pollFirst();
                }
                printer.startLine(token.lineno, indents.get(token.lineno));
            }
            printer.token(token);
        }
    }
}
