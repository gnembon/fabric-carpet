package carpet.script.core;

import carpet.script.core.exception.InternalExpressionException;
import carpet.script.core.value.FunctionUnpackedArgumentsValue;
import carpet.script.core.value.ListValue;
import carpet.script.core.value.Value;

import java.util.ArrayList;
import java.util.List;

public abstract class Fluff
{
    @FunctionalInterface
    public interface TriFunction<A, B, C, R>
    {
        R apply(A a, B b, C c);
    }

    @FunctionalInterface
    public interface QuadFunction<A, B, C, D, R>
    {
        R apply(A a, B b, C c, D d);
    }

    @FunctionalInterface
    public interface QuinnFunction<A, B, C, D, E, R>
    {
        R apply(A a, B b, C c, D d, E e);
    }

    @FunctionalInterface
    public interface SexFunction<A, B, C, D, E, F, R>
    {
        R apply(A a, B b, C c, D d, E e, F f);
    }

    public interface UsageProvider
    {
        String getUsage();
    }

    public interface EvalNode
    {
        /**
         * @return true if function has constant output if arguments are constant and can be evaluated
         * statically (without context)
         */
        boolean pure();

        /**
         * @return true if the requested context type is passed through to the arguments
         * when evaluated statically (see {@link #staticType(Context.Type)})
         */
        boolean transitive();

        /**
         * @return required argument eval type in case its evaluated statically without context but with a given context type
         */
        default Context.Type staticType(Context.Type outerType)
        {
            return transitive() ? outerType : Context.NONE;
        }

    }

    public interface ILazyFunction extends EvalNode
    {
        int getNumParams();

        boolean numParamsVaries();

        LazyValue lazyEval(Context c, Context.Type type, Expression expr, Token token, List<LazyValue> lazyParams);

        static void checkInterrupts()
        {
            if (ScriptHost.mainThread != Thread.currentThread() && Thread.currentThread().isInterrupted())
            {
                throw new InternalExpressionException("Thread interrupted");
            }
        }
        // lazy function has a chance to change execution based on context
    }

    public interface ILazyOperator extends EvalNode
    {
        int getPrecedence();

        boolean isLeftAssoc();

        LazyValue lazyEval(Context c, Context.Type type, Expression e, Token t, LazyValue v1, LazyValue v2);
    }

    public abstract static class AbstractLazyFunction implements ILazyFunction
    {
        protected final String name;
        public final int numParams;
        private final boolean pure;
        private final boolean transitive;

        /**
         * Creates an impure, non-transitive function. Override {@link #pure()} / {@link #transitive()}
         * or use {@link #AbstractLazyFunction(int, String, boolean, boolean)} to change that.
         */
        public AbstractLazyFunction(int numParams, String name)
        {
            this(numParams, name, false, false);
        }

        public AbstractLazyFunction(int numParams, String name, boolean pure, boolean transitive)
        {
            this.numParams = numParams;
            this.name = name;
            this.pure = pure;
            this.transitive = transitive;
        }

        @Override
        public boolean pure()
        {
            return pure;
        }

        @Override
        public boolean transitive()
        {
            return transitive;
        }

        public String getName()
        {
            return name;
        }

        @Override
        public int getNumParams()
        {
            return numParams;
        }

        @Override
        public boolean numParamsVaries()
        {
            return numParams < 0;
        }

        public static List<Value> unpackLazy(List<LazyValue> lzargs, Context c, Context.Type contextType)
        {
            List<Value> args = new ArrayList<>();
            for (LazyValue lv : lzargs)
            {
                Value arg = lv.evalValue(c, contextType);
                if (arg instanceof FunctionUnpackedArgumentsValue)
                {
                    args.addAll(((ListValue) arg).getItems());
                }
                else
                {
                    args.add(arg);
                }
            }
            return args;
        }

        public List<Value> unpackArgs(List<LazyValue> lzargs, Context c, Context.Type contextType)
        {
            List<Value> args = unpackLazy(lzargs, c, contextType);
            if (!numParamsVaries() && getNumParams() != args.size())
            {
                throw new InternalExpressionException("Function " + getName() + " expected " + getNumParams() + " parameters, got " + args.size());
            }
            return args;
        }

        public static List<LazyValue> lazify(List<Value> args)
        {
            List<LazyValue> lzargs = new ArrayList<>(args.size());
            args.forEach(v -> lzargs.add((c, t) -> v));
            return lzargs;
        }
    }

    public abstract static class AbstractFunction extends AbstractLazyFunction
    {
        public AbstractFunction(int numParams, String name)
        {
            this(numParams, name, true);
        }

        public AbstractFunction(int numParams, String name, boolean pure)
        {
            super(numParams, name, pure, false);
        }

        public abstract Value eval(List<Value> parameters);

        @Override
        public LazyValue lazyEval(Context cc, Context.Type type, Expression e, Token t, List<LazyValue> lazyParams)
        {
            // eager evaluation always ignores the required type and evals params by none default
            return (c, ignoredType) -> {
                ILazyFunction.checkInterrupts();
                try
                {
                    return eval(unpackArgs(lazyParams, c, Context.Type.NONE));
                }
                catch (RuntimeException exc)
                {
                    throw Expression.handleCodeException(cc, exc, e, t);
                }
            };
        }
    }

    public abstract static class AbstractLazyOperator implements ILazyOperator
    {
        private final int precedence;
        private final boolean leftAssoc;
        private final boolean pure;
        private final boolean transitive;

        /**
         * Creates an impure, non-transitive operator. Override {@link #pure()} / {@link #transitive()}
         * or use {@link #AbstractLazyOperator(int, boolean, boolean, boolean)} to change that.
         */
        public AbstractLazyOperator(int precedence, boolean leftAssoc)
        {
            this(precedence, leftAssoc, false, false);
        }

        public AbstractLazyOperator(int precedence, boolean leftAssoc, boolean pure, boolean transitive)
        {
            this.precedence = precedence;
            this.leftAssoc = leftAssoc;
            this.pure = pure;
            this.transitive = transitive;
        }

        @Override
        public int getPrecedence()
        {
            return precedence;
        }

        @Override
        public boolean isLeftAssoc()
        {
            return leftAssoc;
        }

        @Override
        public boolean pure()
        {
            return pure;
        }

        @Override
        public boolean transitive()
        {
            return transitive;
        }
    }

    public abstract static class AbstractOperator extends AbstractLazyOperator
    {
        public AbstractOperator(int precedence, boolean leftAssoc)
        {
            super(precedence, leftAssoc, true, false);
        }

        public abstract Value eval(Value v1, Value v2);

        @Override
        public LazyValue lazyEval(Context cc, Context.Type type, Expression e, Token t, LazyValue v1, LazyValue v2)
        {
            return (c, typeIgnored) -> {
                try
                {
                    return eval(v1.evalValue(c, Context.Type.NONE), v2.evalValue(c, Context.Type.NONE));
                }
                catch (RuntimeException exc)
                {
                    throw Expression.handleCodeException(cc, exc, e, t);
                }
            };
        }
    }
}
