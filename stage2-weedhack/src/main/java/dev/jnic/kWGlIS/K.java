package dev.jnic.kWGlIS;

abstract class K {
   final int L;
   final int M;

   K(int var1, int var2) {
      this.L = var1;
      this.M = (1 << var2) - 1;
   }
}
