package common;

import java.math.BigInteger;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import peernet.config.Configuration;
import peernet.core.Control;
import peernet.core.Network;



public class InitIDs implements Control
{
  private static final String PAR_BITS = "bits";

  int bits;
  Random rnd;

  public InitIDs(String prefix)
  {
    bits = Configuration.getInt(prefix+"."+PAR_BITS);
    rnd = new Random(0);
  }



  @Override
  public boolean execute()
  {
    int netsize = Network.size();
    BigInteger numIDs = BigInteger.ONE.shiftLeft(bits);

    assert numIDs.compareTo(BigInteger.valueOf(netsize)) >= 0: "Not enough IDs ("+numIDs+") to cover all nodes ("+netsize+")";

    // Select all IDs, placing them in a set, to prevent duplicates.
    Set<BigInteger> idSet = new HashSet<BigInteger>();
    while (idSet.size() < netsize)
      idSet.add(new BigInteger(bits, rnd));

    int i = 0;
    for (BigInteger id: idSet)
    {
      System.err.print("\rSetting node "+i+" to ID "+id);
      ((DHTNode) Network.get(i)).setPeerID(id);
      i++;
    }
    System.err.println();

    return false;
  }
}
