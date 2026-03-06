package dev.jnic.kWGlIS;

import java.io.DataInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Objects;

public class JNICLoader extends InputStream {
   public static ByteBuffer z = ByteBuffer.allocateDirect(64).order(ByteOrder.LITTLE_ENDIAN);
   private String V;
   private DataInputStream b;
   private F c;
   private H d;
   private V e;
   private int f = 0;
   private boolean g = false;
   private boolean h = true;
   private boolean i = true;
   private boolean j = false;
   private IOException k = null;
   private final byte[] l = new byte[1];

   public JNICLoader(InputStream var1) {
      this(var1, 8388608, null);
   }

   public JNICLoader(InputStream var1, int var2, byte[] var3) {
      this(var1, var2, var3, (byte)0);
   }

   private JNICLoader(InputStream var1, int var2, byte[] var3, byte var4) {
      if (var1 == null) {
         throw new NullPointerException();
      } else {
         this.b = new DataInputStream(var1);
         this.d = new H();
         F var10001;
         if (var2 >= 4096 && var2 <= 2147483632) {
            var10001 = new F(var2 + 15 & -16, var3);
            this.c = var10001;
            if (var3 != null && var3.length > 0) {
               this.h = false;
            }
         } else {
            throw new IllegalArgumentException();
         }
      }
   }

   public int read() {
      return this.read(this.l, 0, 1) == -1 ? -1 : this.l[0] & 0xFF;
   }

   public int read(byte[] var1, int var2, int var3) {
      if (var2 < 0 || var3 < 0 || var2 + var3 < 0 || var2 + var3 > var1.length) {
         throw new IndexOutOfBoundsException();
      } else if (var3 == 0) {
         return 0;
      } else if (this.b == null) {
          try {
              throw new IOException();
          } catch (IOException ex) {
              throw new RuntimeException(ex);
          }
      } else if (this.k != null) {
          try {
              throw this.k;
          } catch (IOException ex) {
              throw new RuntimeException(ex);
          }
      } else if (this.j) {
         return -1;
      } else {
         try {
            int var4 = 0;

            while (var3 > 0) {
               if (this.f == 0) {
                  int var6;
                  if ((var6 = this.b.readUnsignedByte()) == 0) {
                     this.j = true;
                     this.b();
                  } else {
                     if (var6 < 224 && var6 != 1) {
                        if (this.h) {
                           throw new IOException();
                        }
                     } else {
                        this.i = true;
                        this.h = false;
                        F var8 = this.c;
                        this.c.o = 0;
                        var8.p = 0;
                        var8.q = 0;
                        var8.r = 0;
                        var8.m[var8.n - 1] = 0;
                     }

                     if (var6 >= 128) {
                        this.g = true;
                        this.f = (var6 & 31) << 16;
                        this.f = this.f + this.b.readUnsignedShort() + 1;
                        int var7 = this.b.readUnsignedShort() + 1;
                        if (var6 >= 192) {
                           this.i = false;
                           if ((var6 = this.b.readUnsignedByte()) > 224) {
                              throw new IOException();
                           }

                           int var9 = var6 / 45;
                           int var17;
                           int var10 = (var17 = var6 - var9 * 9 * 5) / 9;
                           if ((var6 = var17 - var10 * 9) + var10 > 4) {
                              throw new IOException();
                           }

                           this.e = new V(this.c, this.d, var6, var10, var9);
                        } else {
                           if (this.i) {
                              throw new IOException();
                           }

                           if (var6 >= 160) {
                              this.e.c();
                           }
                        }

                        DataInputStream var19 = this.b;
                        H var23 = this.d;
                        if (var7 < 5) {
                           throw new IOException();
                        }

                        if (var19.readUnsignedByte() != 0) {
                           throw new IOException();
                        }

                        var23.X = var19.readInt();
                        var23.W = -1;
                        int var26 = var7 - 5;
                        var23.p = var23.m.length - var26;
                        var19.readFully(var23.m, var23.p, var26);
                     } else {
                        if (var6 > 2) {
                           throw new IOException();
                        }

                        this.g = false;
                        this.f = this.b.readUnsignedShort() + 1;
                     }
                  }

                  if (this.j) {
                     if (var4 == 0) {
                        return -1;
                     }

                     return var4;
                  }
               }

               int var5 = Math.min(this.f, var3);
               if (!this.g) {
                  DataInputStream var20 = this.b;
                  F var12 = this.c;
                  int var24 = Math.min(this.c.n - var12.p, var5);
                  var20.readFully(var12.m, var12.p, var24);
                  var12.p += var24;
                  if (var12.q < var12.p) {
                     var12.q = var12.p;
                  }
               } else {
                  F var13 = this.c;
                  if (this.c.n - var13.p <= var5) {
                     var13.r = var13.n;
                  } else {
                     var13.r = var13.p + var5;
                  }

                  this.e.d();
               }

               F var14 = this.c;
               int var25 = this.c.p - var14.o;
               if (var14.p == var14.n) {
                  var14.p = 0;
               }

               System.arraycopy(var14.m, var14.o, var1, var2, var25);
               var14.o = var14.p;
               var2 += var25;
               var3 -= var25;
               var4 += var25;
               this.f -= var25;
               if (this.f == 0) {
                  H var15 = this.d;
                  if (this.d.p != var15.m.length || var15.X != 0 || this.c.s > 0) {
                     throw new IOException();
                  }
               }
            }

            return var4;
         } catch (IOException var11) {
            this.k = var11;
             try {
                 throw var11;
             } catch (IOException ex) {
                 throw new RuntimeException(ex);
             }
         }
      }
   }

   public int available() {
      if (this.b == null) {
          try {
              throw new IOException("closed");
          } catch (IOException ex) {
              throw new RuntimeException(ex);
          }
      } else if (this.k != null) {
          try {
              throw this.k;
          } catch (IOException ex) {
              throw new RuntimeException(ex);
          }
      } else {
          try {
              return this.g ? this.f : Math.min(this.f, this.b.available());
          } catch (IOException ex) {
              throw new RuntimeException(ex);
          }
      }
   }

   private void b() {
      if (this.c != null) {
         this.c = null;
         this.d = null;
      }
   }

   public void close() {
      if (this.b != null) {
         this.b();

         try {
             try {
                 this.b.close();
             } catch (IOException ex) {
                 throw new RuntimeException(ex);
             }
         } finally {
            this.b = null;
         }
      }
   }

   public static void init() {
   }

   static {
      String var0 = System.getProperty("os.name").toLowerCase();
      String var1 = System.getProperty("os.arch").toLowerCase();
      long var2 = 0L;
      long var4 = 0L;
      if (var0.contains("win") && (var1.equals("x86_64") || var1.equals("amd64"))) {
         var2 = 0L;
         var4 = 516608L;
         z.putInt(-1067300186);
         z.putInt(-959649730);
         z.putInt(102530242);
         z.putInt(73952528);
         z.putInt(1516199748);
         z.putInt(-1113305662);
         z.putInt(-2001511269);
         z.putInt(-2086629445);
      }

      if (var0.contains("win") && var1.equals("aarch64")) {
         var2 = 516608L;
         var4 = 986112L;
         z.putInt(2131020347);
         z.putInt(445163386);
         z.putInt(721365640);
         z.putInt(1058355249);
         z.putInt(479470975);
         z.putInt(1170386939);
         z.putInt(1038533348);
         z.putInt(1350834668);
      }

      if (var2 == var4) {
         throw new UnsatisfiedLinkError("Platform not supported: " + var0 + "/" + var1);
      } else {
         File var6;
         try {
            var6 = File.createTempFile("lib", null);
            var6.deleteOnExit();
            if (!var6.exists()) {
               throw new IOException();
            }
         } catch (IOException var19) {
            throw new UnsatisfiedLinkError("Failed to create temp file");
         }

         byte[] var7 = new byte[2048];

         try {
            JNICLoader var8 = new JNICLoader(
                    (InputStream)Objects.requireNonNull(JNICLoader.class.getResourceAsStream("/dev/jnic/lib/43072760-0388-4d20-83c3-edcc17b3391a.dat"))
            );

            try {
               FileOutputStream var9 = new FileOutputStream(var6);

               try {
                  long var10 = 0L;

                  while (var10 < var2) {
                     long var12 = var8.skip(var2 - var10);
                     if (var12 <= 0L) {
                        throw new IOException("failed to skip: " + var10);
                     }

                     var10 += var12;
                  }

                  while (var10 < var4) {
                     int var20 = var8.read(var7, 0, (int)Math.min(var7.length, var4 - var10));
                     var9.write(var7, 0, var20);
                     var10 += var20;
                  }
               } catch (Throwable var16) {
                  try {
                     var9.close();
                  } catch (Throwable var15) {
                     var16.addSuppressed(var15);
                  }

                  throw var16;
               }

               var9.close();
            } catch (Throwable var17) {
               try {
                  var8.close();
               } catch (Throwable var14) {
                  var17.addSuppressed(var14);
               }

               throw var17;
            }

            var8.close();
         } catch (IOException var18) {
            throw new UnsatisfiedLinkError("Failed to extract file: " + var18.getMessage());
         }

         z.putInt(341634696);
         z.putInt(-1307404740);
         z.putInt(1520302312);
         System.load(var6.getAbsolutePath());
      }
   }
}
