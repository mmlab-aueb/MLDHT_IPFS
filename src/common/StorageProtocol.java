/*
 * Created on Dec 30, 2020 by Spyros Voulgaris
 *
 */
package common;

import java.math.BigInteger;

public interface StorageProtocol
{
  /**
   * Stores the tuple <key,value> in the DHT.
   */
  public abstract void store(BigInteger key, long value);

  /**
   * Looks up the tuple <key,value> in the DHT.
   */
  public abstract void lookup(BigInteger key);

  public abstract void reset();

  /**
   * for logging purposes.. 
   * */
   public abstract boolean haveKeyLocally(BigInteger _key);
}
