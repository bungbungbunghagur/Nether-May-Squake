package com.nethermaysquake.goop.data;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import java.util.Stack;
import java.util.Map.Entry;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.util.RandomSource;
import org.joml.Vector2f;

public record Calculatable(String formula) {
   public static final Codec<Calculatable> CODEC = Codec.either(
         YayCodecs.stringResolver(Calculatable::formula, Calculatable::new), Codec.FLOAT.xmap(i -> new Calculatable(String.valueOf(i)), i -> i.calculate(Map.of()))
      )
      .xmap(YayCodecs::unwrap, Either::left);

   static float clamp(float value, float min, float max) {
      return Math.max(min, Math.min(max, value));
   }

   public float calculate(Map<String, Float> vars) {
      String curFormula = this.formula.replace(" ", "");

      for (Entry<String, Float> var : vars.entrySet()) {
         curFormula = curFormula.replace(var.getKey(), var.getValue().toString());
      }

      curFormula = Calculatable.Func.resolveFunctions(curFormula);
      curFormula = this.resolveBrackets(curFormula);
      Pattern pattern = Pattern.compile("[A-Za-z]+");
      Matcher matcher = pattern.matcher(curFormula);

      while (matcher.find()) {
         curFormula = curFormula.replace(matcher.group(), "0");
      }

      return this.eval(curFormula);
   }

   String resolveBrackets(String equation) {
      Stack<Integer> open = new Stack<>();

      for (int i = 0; i < equation.length(); i++) {
         if (equation.charAt(i) == '(') {
            open.push(i + 1);
         } else if (!open.isEmpty() && equation.charAt(i) == ')') {
            String content = equation.substring(open.peek(), i);
            String resolved = this.resolveBrackets(content);
            equation = equation.replace("(" + content + ")", resolved);
            i = open.pop();
         }
      }

      return equation;
   }

   float eval(String equation) {
      String[] segments;
      boolean skipAddition;
      do {
         segments = equation.split("((?=[+\\-/*])|(?<=[+\\-/*]))");
         if (segments.length == 1) {
            if (equation.isEmpty()) {
               return 0.0F;
            }

            return Float.parseFloat(equation);
         }

         skipAddition = false;

         for (int i = 0; i < segments.length - 1; i++) {
            if (segments[i + 1].equals("*")) {
               equation = equation.replace(
                  segments[i] + "*" + segments[i + 2], String.valueOf(Float.parseFloat(segments[i]) * Float.parseFloat(segments[i + 2]))
               );
               skipAddition = true;
               break;
            }

            if (segments[i + 1].equals("/")) {
               equation = equation.replace(
                  segments[i] + "/" + segments[i + 2], String.valueOf(Float.parseFloat(segments[i]) / Float.parseFloat(segments[i + 2]))
               );
               skipAddition = true;
               break;
            }
         }
      } while (skipAddition);

      float result = Float.parseFloat(segments[0]);

      for (int i = 0; i < segments.length - 1; i++) {
         if (segments[i + 1].equals("+")) {
            result += Float.parseFloat(segments[i + 2]);
            i++;
         } else if (segments[i + 1].equals("-")) {
            result -= Float.parseFloat(segments[i + 2]);
            i++;
         }
      }

      return result;
   }

   public static record Color(Calculatable r, Calculatable g, Calculatable b, Calculatable a) implements IColor {
      public static final Codec<Calculatable.Color> CODEC = Calculatable.CODEC
         .listOf()
         .comapFlatMap(Calculatable.Color::map, color -> List.of(color.r, color.g, color.b, color.a));

      static DataResult<Calculatable.Color> map(List<Calculatable> list) {
         return list.size() >= 3
            ? DataResult.success(new Calculatable.Color(list.get(0), list.get(1), list.get(2), list.size() >= 4 ? list.get(3) : new Calculatable("1")))
            : DataResult.error(() -> "Input is not a List of 3 or 4 Elements.");
      }

      @Override
      public int getColor(Map<String, Float> vars) {
         return new java.awt.Color(this.r.calculate(vars), this.g.calculate(vars), this.b.calculate(vars), this.a.calculate(vars)).getRGB();
      }
   }

   public static record Func(String id, Function<Float[], Float> processor) {
      static final RandomSource rand = RandomSource.create();
      static final Calculatable.Func MAX = new Calculatable.Func("max", i -> Math.max(i[0], i[1]));
      static final Calculatable.Func MIN = new Calculatable.Func("min", i -> Math.min(i[0], i[1]));
      static final Calculatable.Func CLAMP = new Calculatable.Func("clamp", i -> clamp(i[0], i[1], i[2]));
      static final Calculatable.Func RANDOM_FLOAT = new Calculatable.Func("rand", i -> {
         if (i.length >= 2) {
            return i[0] + rand.nextFloat() * (i[1] - i[0]);
         } else {
            return i.length == 1 ? rand.nextFloat() * i[0] : rand.nextFloat();
         }
      });
      static final Calculatable.Func RANDOM_BOOL = new Calculatable.Func(
         "randb", i -> i.length > 0 ? rand.nextFloat() > i[0] ? 1.0F : 0.0F : (double)rand.nextFloat() > 0.5 ? 1.0F : 0.0F
      );
      static final Calculatable.Func POWER = new Calculatable.Func("pow", i -> (float)Math.pow((double)i[0].floatValue(), (double)i[1].floatValue()));
      public static final Calculatable.Func[] ALL_FUNCS = new Calculatable.Func[]{MAX, MIN, CLAMP, RANDOM_FLOAT, RANDOM_BOOL, POWER};

      public static String resolveFunctions(String formula) {
         for (Calculatable.Func f : ALL_FUNCS) {
            formula = resolveFunc(f, formula);
         }

         return formula;
      }

      static String resolveFunc(Calculatable.Func func, String formula) {
         String prefix = func.id + "(";
         String processing = formula;

         while (!processing.isEmpty()) {
            if (!processing.startsWith(prefix)) {
               processing = processing.substring(1);
            } else {
               int depth = 1;
               String content = processing.substring(prefix.length());

               for (int i = 0; i < content.length(); i++) {
                  if (content.charAt(i) == '(') {
                     depth++;
                  } else if (content.charAt(i) == ')') {
                     if (--depth <= 0) {
                        content = content.substring(0, i);
                        break;
                     }
                  }
               }

               String[] args = content.split(",");
               if (args.length == 1 && args[0].isEmpty()) {
                  args = new String[0];
               }

               Float[] processedArgs = new Float[args.length];

               for (int ix = 0; ix < args.length; ix++) {
                  processedArgs[ix] = new Calculatable(args[ix]).calculate(Map.of());
               }

               formula = formula.replace(prefix + content + ")", String.valueOf(func.processor.apply(processedArgs)));
               processing = processing.substring(prefix.length() + content.length() + 1);
            }
         }

         return formula;
      }
   }

   public static record Range(Calculatable min, Calculatable max) {
      public static final Codec<Calculatable.Range> CODEC = RecordCodecBuilder.create(
         instance -> instance.group(
                  Calculatable.CODEC.fieldOf("min").forGetter(Calculatable.Range::min), Calculatable.CODEC.fieldOf("max").forGetter(Calculatable.Range::max)
               )
               .apply(instance, Calculatable.Range::new)
      );

      public Vector2f calculateRange(Map<String, Float> vars) {
         return new Vector2f(this.min.calculate(vars), this.max.calculate(vars));
      }

      public float getRandomValue(Map<String, Float> vars, net.minecraft.util.RandomSource random) {
         Vector2f range = this.calculateRange(vars);
         return range.x + random.nextFloat() * (range.y - range.x);
      }
   }
}
