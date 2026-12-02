package common;

import java.math.BigInteger;

import kademlia.Utils;
import peernet.core.Node;
import peernet.core.Peer;



public class DHTPeer extends Peer
{
  private static final long serialVersionUID = 8888084052798443083L;
  public BigInteger peerID;
  private int clusterId;
  private int counter; //Node.java has counter and index per node
  private int nodeIndex;


  /**
   * Default constructor
   *
   * @param node
   * @param kademliaPid
   */
  public DHTPeer(Node node, int pid)
  {
    super(node, pid);
    peerID = ((DHTNode) node).getPeerID();
    clusterId = ((DHTNode) node).getClusterID();
    counter = ((DHTNode) node).getCounter();
    nodeIndex = node.getIndex();

  }

  public boolean equals(Object other)
  {
    return ((DHTPeer) other).peerID == peerID;
  }


  public String toString()
  {
    return (peerID) + " clusterID " + clusterId;
  }
  
  public int getNodeIndex() {
	  return nodeIndex;
  }
  
  
  public int getClusterId() {
	  return clusterId;
  }
  
  public int getCounter() {
	  return counter;
  }
  
  public BigInteger getPeerID() {
	  return peerID;
  }


}
