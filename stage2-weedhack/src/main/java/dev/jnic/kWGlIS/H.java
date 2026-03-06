package dev.jnic.kWGlIS;

import java.io.IOException;

public final class H extends Y {
   public final byte[] m = new byte[65531];
   public int p = this.m.length;

   @Override
   public final void e() {
      if ((this.W & 0xFF000000) == 0) {
         try {
            this.X = this.X << 8 | this.m[this.p++] & 255;
            this.W <<= 8;
         } catch (ArrayIndexOutOfBoundsException var1) {
            throw new IOException();
         }
      }
   }
}
