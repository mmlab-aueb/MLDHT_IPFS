/*
 * Created on Dec 9, 2020 by Spyros Voulgaris
 *
 */
package common;

import java.math.BigInteger;
import java.util.ArrayList;

import kademlia.Utils;
import peernet.core.Peer;
import peernet.core.Protocol;

public abstract class DHTProtocol extends Protocol
{
	public PeerProfile peerProfile; //contains churn pattern and location ID for H-DHT experiments based on IPFS logs
	public boolean isInitialized; // true when node has performed JOIN action, false when node has performed LEAVE action 
	
	public DHTProtocol(String prefix)
  {
    super(prefix);
    peerProfile = new PeerProfile();
    isInitialized = true;
  }



  /**
   * Sets the peerID for this node.
   */
  public void setPeerID(BigInteger id)
  {
    assert false: "No one should set the DHT ID!";
    ((DHTNode) myNode()).setPeerID(id);
  }

  public void setClusterID(int id) {
    ((DHTNode) myNode()).setClusterID(id);
  }

  public int getClusterID() {
    return ((DHTNode) myNode()).getClusterID();
  }


  /**
   * Gets the peerID of this node.
   */
  public BigInteger getPeerID()
  {
    return ((DHTNode) myNode()).getPeerID();
  }



  public String toString()
  {
    return Utils.pr(getPeerID());
  }

	public void setPeerProfile(PeerProfile _peerProfile) {
		peerProfile = _peerProfile;		
		DHTLogger.logDebug(myNode().getIndex()+"", "Updated profile: churnEvents: "+peerProfile.getChurnEventTime().size()+" -> "+peerProfile.getChurnEventTime());
	}


  public abstract Peer getNextHop(BigInteger targetID);



  public abstract ArrayList<Peer> getReplicaPeers(BigInteger targetID);
}
