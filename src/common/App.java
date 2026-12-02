/*
 * Created on Oct 9, 2020 by Spyros Voulgaris
 *
 */
package common;

import java.math.BigInteger;
import java.util.Iterator;
import java.util.Random;
import java.util.Vector;

import kademlia.KademliaStorage;
import kademlia.Utils;
import peernet.config.Configuration;
import peernet.core.Control;
import peernet.core.Network;



public class App implements Control
{
	private static final String PAR_DHTPROTOCOL = "dhtprotocol";
  private static final String PAR_PROTOCOL = "protocol";
  private static final String PAR_BITS = "bits";
  private static final String PAR_REPS = "count";

  int storagePid, dhtPid;
  int bits;
  int value = 0;
  int count = 0;
  int reps;
  Random r;

  Vector<BigInteger> validKeys = new Vector<BigInteger>();



  public App(String prefix)
  {
	dhtPid = Configuration.getPid(prefix+"."+PAR_DHTPROTOCOL);
    storagePid = Configuration.getPid(prefix+"."+PAR_PROTOCOL);
    bits = Configuration.getInt(prefix+"."+PAR_BITS);
    reps = Configuration.getInt(prefix+"."+PAR_REPS);
    r = new Random(0);
  }

  int lookups =0;


  @Override
  public boolean execute()
  {
    int index = r.nextInt(Network.size());
    
    //make sure the node is active in case of protocol-level churn implementation (using IPFS logs)
    DHTProtocol dhtProt = (DHTProtocol) Network.get(index).getProtocol(dhtPid);
    while (!(dhtProt.isInitialized && dhtProt.peerProfile.isActive())) {
    	index = r.nextInt(Network.size());
    	dhtProt = (DHTProtocol) Network.get(index).getProtocol(dhtPid);	
    }
    // Get reference to starting node's Storage protocol
    StorageProtocol storageProt = (StorageProtocol) Network.get(index).getProtocol(storagePid);
   
    if (r.nextInt(4)< 1 || validKeys.isEmpty())  // 1/3
    {
      // STORE
      BigInteger key = new BigInteger(bits, r);
      validKeys.add(key);
      DHTLogger.logInfo("APP",  "Store: " + (key) +" at node "+index);
      storageProt.store(key, value++);
    }
    else
    {
        // 5 times out of 10, lookup existing keys
        BigInteger key = validKeys.get(r.nextInt(validKeys.size()));
        int availableSources = estimateAvailableSources(key);
        DHTLogger.logInfo("APP",  "Lookup "+(lookups++)+" ("+count+"/"+reps+") "+ (key) + " at node "+index + " #availableSources "+availableSources);
        storageProt.lookup(key);
    }

    // If we have executed 'reps' times, return true to end experiment
    return (++count == reps);
    //return false;
  }
  //estimate the number of nodes that currently have the key in their storage
  private int estimateAvailableSources(BigInteger _key){
	  int counter=0;
	  for (int i=0;i<Network.size(); i++){
		   StorageProtocol sprot = (StorageProtocol) Network.get(i).getProtocol(storagePid);
		   if (sprot.haveKeyLocally(_key)){
				counter++;
			}
		  }
		return counter;
	  }
}
