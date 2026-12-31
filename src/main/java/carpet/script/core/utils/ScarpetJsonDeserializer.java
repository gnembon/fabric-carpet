package carpet.script.core.utils;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;

import carpet.script.core.value.ListValue;
import carpet.script.core.value.MapValue;
import carpet.script.core.value.NumericValue;
import carpet.script.core.value.StringValue;
import carpet.script.core.value.Value;

public class ScarpetJsonDeserializer implements JsonDeserializer<Value>
{
    /**
     * Gson used for scarpet JSON handling, able to decode JSON straight into scarpet {@link Value}s
     */
    public static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().registerTypeAdapter(Value.class, new ScarpetJsonDeserializer()).create();

    @Override
    public Value deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext context) throws JsonParseException
    {
        return parseElement(json);
    }

    private Value parseElement(JsonElement element) throws JsonParseException
    {
        if (element.isJsonObject())
        {
            return parseMap(element.getAsJsonObject());
        }
        else if (element.isJsonArray())
        {
            return parseList(element.getAsJsonArray());
        }
        else if (element.isJsonPrimitive())
        {
            return parsePrimitive(element.getAsJsonPrimitive());
        }
        return Value.NULL;
    }

    private Value parseMap(JsonObject jsonMap) throws JsonParseException
    {
        Map<Value, Value> map = new HashMap<>();
        jsonMap.entrySet().forEach(entry -> map.put(new StringValue(entry.getKey()), parseElement(entry.getValue())));
        return MapValue.wrap(map);
    }

    private Value parseList(JsonArray jsonList) throws JsonParseException
    {
        List<Value> list = new ArrayList<>();
        jsonList.forEach(elem -> list.add(parseElement(elem)));
        return new ListValue(list);
    }

    private Value parsePrimitive(JsonPrimitive primitive) throws JsonParseException
    {
        if (primitive.isString())
        {
            return new StringValue(primitive.getAsString());
        }
        else if (primitive.isBoolean())
        {
            return primitive.getAsBoolean() ? Value.TRUE : Value.FALSE;
        }
        else if (primitive.isNumber())
        {
            return NumericValue.of(primitive.getAsNumber());
        }
        return Value.NULL;
    }
}
