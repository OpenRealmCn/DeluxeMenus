package com.extendedclip.deluxemenus.nms;

import com.extendedclip.deluxemenus.nms.v1_12_R1.NMS_1_12_R1;
import com.extendedclip.deluxemenus.nms.v1_13_R1.NMS_1_13_R1;
import com.extendedclip.deluxemenus.nms.v1_13_R2.NMS_1_13_R2;
import com.extendedclip.deluxemenus.nms.v1_14_R1.NMS_1_14_R1;
import com.extendedclip.deluxemenus.nms.v1_15_R1.NMS_1_15_R1;
import com.extendedclip.deluxemenus.nms.v1_16_R1.NMS_1_16_R1;
import com.extendedclip.deluxemenus.nms.v1_16_R2.NMS_1_16_R2;
import me.clip.placeholderapi.PlaceholderAPIPlugin;

public class NMS {
   private NmsAccessor nms;
   private boolean hasPersistentMetaAPI = true;

   public boolean setupAccessor() {
      switch (PlaceholderAPIPlugin.getServerVersion().getVersion()) {
         case "v1_12_R1":
            this.hasPersistentMetaAPI = false;
            this.nms = new NMS_1_12_R1();
            break;
         case "v1_13_R1":
            this.nms = new NMS_1_13_R1();
            break;
         case "v1_13_R2":
            this.nms = new NMS_1_13_R2();
            break;
         case "v1_14_R1":
            this.nms = new NMS_1_14_R1();
            break;
         case "v1_15_R1":
            this.nms = new NMS_1_15_R1();
            break;
         case "v1_16_R1":
            this.nms = new NMS_1_16_R1();
            break;
         case "v1_16_R2":
            this.nms = new NMS_1_16_R2();
            break;
         default:
            this.hasPersistentMetaAPI = false;
      }

      return this.isAvailable();
   }

   public boolean isAvailable() {
      return this.nms != null;
   }

   public NmsAccessor getAccessor() {
      return this.nms;
   }

   public boolean hasPersistentMetaAPI() {
      return this.hasPersistentMetaAPI;
   }
}
