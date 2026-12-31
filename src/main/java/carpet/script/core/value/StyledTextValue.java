package carpet.script.core.value;

import org.jspecify.annotations.Nullable;

import java.io.Console;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Text with styles, as {@code format()} makes it outside of Minecraft, where there are no Minecraft text components.
 * Like formatted text in game, it's a {@code 'text'} value whose string is its plain text, so using it as a string drops
 * the styles, while printed to a terminal it shows them, as ANSI codes.
 */
public class StyledTextValue extends StringValue
{
    // the style codes of format(), in the order the game applies them, so that later colours win, see carpet.utils.Messenger
    private static final String COLOR_CODES = "wymrcltfgdpnqevk";
    // the closest ANSI colours: Minecraft's named colours are the classic 16 colour palette.
    // White, the default, is left to the terminal, to stay readable on light backgrounds
    private static final String[] ANSI_COLORS = {null, "93", "95", "91", "96", "92", "94", "90", "37", "33", "35", "31", "36", "32", "34", "30"};
    private static final Pattern HEX_COLOR = Pattern.compile("#([0-9a-fA-F]{6})");
    private static final String DECORATORS = "?!^@&";

    private static final boolean STYLED_OUTPUT = styledOutput();

    /**
     * A piece of text in one style
     *
     * @param ansi the parameters of the ANSI code that styles the text, empty for none
     */
    private record Segment(String text, String ansi)
    {
    }

    private final List<Segment> segments;

    private StyledTextValue(List<Segment> segments)
    {
        super(segments.stream().map(Segment::text).collect(Collectors.joining()));
        this.segments = List.copyOf(segments);
    }

    /**
     * Builds text from components of {@code format()}, like the game does: each is {@code '<style> <text>'}, or a decorator,
     * starting with one of {@code ?!^@&}, which adds a hover text or a click action to the component before it.
     * Decorators have no effect outside of the game.
     */
    public static StyledTextValue compose(List<String> components)
    {
        List<Segment> segments = new ArrayList<>();
        boolean hasPrevious = false;
        for (String component : components)
        {
            if (component.isEmpty())
            {
                hasPrevious = true;
                continue;
            }
            if (Character.isWhitespace(component.charAt(0)))
            {
                component = "w" + component;
            }
            int space = component.indexOf(' ');
            String style = space < 0 ? component : component.substring(0, space);
            String text = space < 0 ? "" : component.substring(space + 1);
            if (hasPrevious && DECORATORS.indexOf(style.charAt(0)) >= 0)
            {
                continue;
            }
            segments.add(new Segment(text, ansiStyle(style)));
            hasPrevious = true;
        }
        return new StyledTextValue(segments);
    }

    private static String ansiStyle(String style)
    {
        List<String> codes = new ArrayList<>();
        if (style.indexOf('b') >= 0)
        {
            codes.add("1");
        }
        if (style.indexOf('i') >= 0)
        {
            codes.add("3");
        }
        if (style.indexOf('u') >= 0)
        {
            codes.add("4");
        }
        if (style.indexOf('s') >= 0)
        {
            codes.add("9");
        }
        // obfuscated text, 'o', has no ANSI equivalent
        String color = null;
        for (int i = 0; i < COLOR_CODES.length(); i++)
        {
            if (style.indexOf(COLOR_CODES.charAt(i)) >= 0)
            {
                color = ANSI_COLORS[i];
            }
        }
        Matcher hex = HEX_COLOR.matcher(style);
        if (hex.find())
        {
            int rgb = Integer.parseInt(hex.group(1), 16);
            color = "38;2;" + (rgb >> 16 & 0xFF) + ";" + (rgb >> 8 & 0xFF) + ";" + (rgb & 0xFF);
        }
        if (color != null)
        {
            codes.add(color);
        }
        return String.join(";", codes);
    }

    /**
     * @return the text with its styles as ANSI codes, for a terminal
     */
    public String toAnsi()
    {
        StringBuilder out = new StringBuilder();
        for (Segment segment : segments)
        {
            if (segment.ansi().isEmpty() || segment.text().isEmpty())
            {
                out.append(segment.text());
            }
            else
            {
                out.append("\u001B[").append(segment.ansi()).append('m').append(segment.text()).append("\u001B[0m");
            }
        }
        return out.toString();
    }

    /**
     * @return how a value is printed to the standard output: styled text shows its styles when the output is a terminal
     */
    public static String displayed(Value value)
    {
        return STYLED_OUTPUT && value instanceof StyledTextValue text ? text.toAnsi() : value.getString();
    }

    /**
     * Styles show on a terminal, unless the NO_COLOR environment variable is set, and FORCE_COLOR shows them anywhere,
     * e.g. for a pager, see no-color.org and force-color.org
     */
    private static boolean styledOutput()
    {
        if (isSet(System.getenv("NO_COLOR")))
        {
            return false;
        }
        if (isSet(System.getenv("FORCE_COLOR")))
        {
            return true;
        }
        Console console = System.console();
        return console != null && console.isTerminal();
    }

    private static boolean isSet(@Nullable String variable)
    {
        return variable != null && !variable.isEmpty();
    }

    /**
     * Joins values with {@code +}, keeping the styles of styled text, like formatted text does in game
     */
    private static Value combine(Value left, Value right)
    {
        List<Segment> joined = new ArrayList<>();
        if (left instanceof StyledTextValue text)
        {
            joined.addAll(text.segments);
        }
        else if (left.isNull())
        {
            return right;
        }
        else
        {
            joined.add(new Segment(left.getString(), ""));
        }
        if (right instanceof StyledTextValue text)
        {
            joined.addAll(text.segments);
        }
        else if (right.isNull())
        {
            return left;
        }
        else
        {
            joined.add(new Segment(right.getString(), ""));
        }
        return new StyledTextValue(joined);
    }

    @Override
    public Value add(Value o)
    {
        return combine(this, o);
    }

    @Override
    protected Value reflectedAdd(Value left)
    {
        return combine(left, this);
    }

    @Override
    public Value clone()
    {
        return new StyledTextValue(segments);
    }

    @Override
    public String getTypeString()
    {
        return "text";
    }
}
