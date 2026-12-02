/*
 * Created on Dec 29, 2020 by Spyros Voulgaris
 *
 */
package common;

import java.math.BigInteger;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import kademlia.Utils;
import peernet.config.Configuration;
import peernet.core.Network;
import peernet.core.Node;

public class DHTNode extends Node
{
  private static final String PAR_BITS = "bits";
  private static int bits;
  private static Random rnd;
  private static Set<BigInteger> idSet;


  private BigInteger peerID;
  private int clusterID;

  private static int nodesCoutner = -1;
  private int counter;



  /**
   * Default constructor
   */
  public DHTNode(String prefix)
  {
    super(prefix);

    bits = Configuration.getInt(prefix+"."+PAR_BITS);
    rnd = new Random(0);

    counter = nodesCoutner;
    //System.out.println("constructor this is ID " + counter + " nodeID " + Utils.pr(peerID));


    int netsize = Network.size();
    BigInteger numIDs = BigInteger.ONE.shiftLeft(bits);

    assert numIDs.compareTo(BigInteger.valueOf(netsize)) >= 0: "Not enough IDs ("+numIDs+") to cover all nodes ("+netsize+")";

    // Prevent duplicates: Store all selected IDs in a set
    idSet = new HashSet<BigInteger>();
  }



  public Object clone()
  {
    DHTNode newNode = (DHTNode) super.clone();

    // BigIntegers are immutable, so shallow-copying is OK
    BigInteger id;
    do
    {
      id = new BigInteger(bits, rnd);
    } while (idSet.contains(id));

    idSet.add(id);
    newNode.peerID = id;

    //int clusterID;
    //newNode.clusterID = clusterID;
    //nodesCoutner++;

      newNode.counter =++ nodesCoutner;

    //System.out.println("this is ID " + newNode.counter + " nodeID " + Utils.pr(newNode.peerID));


    return newNode;
  }

  public int getCounter () {return counter;}

  public void setPeerID(BigInteger id)
  {
    peerID = id;
  }

  public void setClusterID(int id) {clusterID = id;}

  public BigInteger getPeerID()
  {
    return peerID;
  }

  public int getClusterID() {return  clusterID;}
}
