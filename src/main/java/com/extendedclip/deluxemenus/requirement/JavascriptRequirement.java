package com.extendedclip.deluxemenus.requirement;

import com.extendedclip.deluxemenus.DeluxeMenus;
import com.extendedclip.deluxemenus.menu.MenuHolder;
import javax.script.ScriptEngine;
import javax.script.ScriptEngineManager;
import javax.script.ScriptException;
import org.bukkit.Bukkit;

public class JavascriptRequirement extends Requirement {
   private final String expression;
   private static ScriptEngine engine = null;

   public JavascriptRequirement(String expression) {
      this.expression = expression;
      if (engine == null) {
         engine = new ScriptEngineManager().getEngineByName("javascript");
         engine.put("BukkitServer", Bukkit.getServer());
      }
   }

   @Override
   public boolean evaluate(MenuHolder holder) {
      String exp = holder.setPlaceholders(this.expression);

      try {
         engine.put("BukkitPlayer", holder.getViewer());
         Object result = engine.eval(exp);
         if (!(result instanceof Boolean)) {
            this.getInstance().getLogger().severe("Requirement javascript <" + this.expression + "> is invalid and does not return a boolean!");
            return false;
         } else {
            return (Boolean)result;
         }
      } catch (ScriptException | NullPointerException ex) {
         this.getInstance().getLogger().severe("Error in requirement javascript syntax - " + this.expression);
         if (DeluxeMenus.isDebug()) {
            ex.printStackTrace();
         }

         return false;
      }
   }

   public static ScriptEngine getEngine() {
      return engine;
   }

   public static void setEngine(ScriptEngine engine) {
      JavascriptRequirement.engine = engine;
   }
}
