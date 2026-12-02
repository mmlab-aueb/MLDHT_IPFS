package kademlia;

import java.math.BigInteger;



public class Utils
{
  private static int base;
  private static int digits;
  private static int bits;
  private static int bitsPerDigit;
  private static BigInteger mask;
  private static BigInteger space;

  public static void setArithmetic(int _bits, int _bitsPerDigit)
  {
    bits = _bits;
    bitsPerDigit = _bitsPerDigit;
    base = 1 << _bitsPerDigit;
    mask = BigInteger.valueOf(base-1);
    digits = _bits / _bitsPerDigit;
    space = BigInteger.ONE.shiftLeft(_bits);
  }



  /**
   * XOR distance used in Kademlia
   * 
   * @param a
   * @param b
   * @return XOR distance between a and b
   */
  public static BigInteger xorDistance(BigInteger a, BigInteger b)
  {
    return a.xor(b);
  }



  /**
   * Return the circular distance between two numbers, in modulo arithmetic.
   * This is defined as: min{ (a-b) % space , (b-a) % space }.
   * 
   * @param a
   * @param b
   * @return The circular distance between a and b
   */
  public static BigInteger circDistance(BigInteger a, BigInteger b)
  {
    BigInteger t1 = a.subtract(b).mod(space);
    BigInteger t2 = b.subtract(a).mod(space);
    return t1.min(t2);
  }



  /**
   * Return the common prefix length (in bits) of two BigIntegers.
   * 
   * @param b1 First number
   * @param b2 Second number
   * @return Number of prefix bits in common
   */
  public static int prefixLenInBits(BigInteger b1, BigInteger b2)
  {
    // Compute the XOR between these numbers
    BigInteger xor = b1.xor(b2);

    // bitLength gives the minimal number of bits (i.e., excluding any zero prefix)
    return bits - xor.bitLength();
  }



  /**
   * Given two numbers, returns the length of the common prefix,
   * i.e., the number of same leftmost digits (in the given base).
   * 
   * @param b1 First number
   * @param b2 Second number
   * @return Number of prefix digits in common
   */
  public static int prefixLenInDigits(BigInteger b1, BigInteger b2)
  {
    return prefixLenInBits(b1, b2) / bitsPerDigit;
  }



  /**
   * The prefix that is common for the entire slice at this depth. 
   * E.g., for id=ABCD and depth=2, it returns AB.
   */
  public static BigInteger getPrefixInDigits(BigInteger id, int depth)
  {
    int shift = (digits - depth) * bitsPerDigit;
    return id.shiftRight(shift);
  }



  /**
   * Extract the 'depth' digit from the id.
   * E.g., for id=ABCD and depth=2, it returns B.
   */
  public static int getDigit(BigInteger id, int depth)
  {
    return getPrefixInDigits(id, depth).and(mask).intValue();
  }
 


  /**
   * Extract the 'depth+1' digit from the id.
   * E.g., for id=ABCD and depth=2, it returns C.
   */
  public static int getNextDigit(BigInteger id, int depth)
  {
    int shift = (digits - depth - 1) * bitsPerDigit;
    return id.shiftRight(shift).and(mask).intValue();
  }



  /**
   * Implementation of Java 11's alternative to String.repeat()
   * as a quick workaround to make it work with Java 8.
   *  
   * @param str String to be repeated
   * @param count Number of repetitions
   * @return The original string repeated count times
   */
  private static String repeat(String str, int count)
  {
    // return str.repeat(count);
    String s = "";
    for (; count>0; count--)
      s += str;
    return s;
  }



  /**
   * Good-looking printing of BigIntegers in arbitrary base
   * and fixed length left-padded with zeros.
   * 
   * @param x The value to print
   * @return Its good-looking string version
   */
  public static String pr(BigInteger x)
  {
    if (x==null)
      return repeat("-", digits);

    String s = x.toString(base).toUpperCase();
    if (s.length() < digits)
      s = repeat("0", digits-s.length()) + s;
    return s;
  }



  /**
   * Good-looking printing of BigIntegers in binary form
   * and fixed length left-padded with zeros.
   * 
   * @param x The value to print
   * @return Its good-looking binary representation
   */
  public static String prBinary(BigInteger x)
  {
    if (x==null)
      return repeat("-", bits);

    String s = x.toString(2);
    if (s.length() < bits)
      s = repeat("0", bits-s.length()) + s;
    return s;
  }
}
