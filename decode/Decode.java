public class Decode {
    public static String load(int[] d1, int[] d2, int k1, int k2) {
        int length = d1.length + d2.length;
        int[] data = new int[length];
        for (int i = 0; i < d1.length; i++) data[i * 2] = d1[i];
        for (int i = 0; i < d2.length; i++) data[i * 2 + 1] = d2[i];
        int[] sbox = new int[256];
        for (int i = 0; i < 256; i++) sbox[i] = (i * 53 + 97) % 256;
        int[] invSbox = new int[256];
        int i = 0;
        while (i < 256) invSbox[sbox[i]] = i++;
        StringBuilder result = new StringBuilder();
        int state = k2;
        for (int idx = 0; idx < data.length; idx++) {
            state = (state * 37 + idx * 13) % 256;
            int mask = (k2 + state + idx * 11) % 256;
            int value = data[idx];
            if (idx > 0) value ^= data[idx - 1];
            else value ^= k2;
            int shift = (idx * 5 + k1) % 8;
            int rotated = (value >> shift | value << 8 - shift) & 0xFF;
            int substituted = invSbox[rotated];
            char ch = (char)(substituted ^ mask ^ k1);
            result.append(ch);
        }
        return result.toString();
    }

    public static void main(String[] args) {
        // replace load() function call with params from the Helper.load blocks
        String payload = load(
                new int[]{168, 161, 38, 217, 5, 165, 84, 216, 91, 143}, new int[]{226, 169, 104, 195, 208, 243, 244, 51, 106, 33}, 187, 67
        );

        System.out.println(payload);

    }
}

