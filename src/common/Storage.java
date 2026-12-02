/*
 * Created on Oct 9, 2020 by Spyros Voulgaris
 *
 */
package common;

import java.math.BigInteger;
import java.util.HashMap;

import kademlia.Utils;
import peernet.core.CommonState;
import peernet.core.Peer;
import peernet.core.Protocol;
import peernet.transport.Address;

public class Storage extends Protocol implements StorageProtocol
{
  static int pid;
  HashMap<BigInteger,Long> myStorage;

  enum Type {STORE, LOOKUP, REPLICATE};

  class Message
  {
    Type type;
    BigInteger key;
    long value;
    Peer origin;
    int hops;
    long time;
  }


  public Storage(String prefix)
  {
    super(prefix);

    pid = settings.getLinkable();
  }

  public Storage clone()
  {
    Storage s = (Storage) super.clone();
    s.myStorage = new HashMap<BigInteger,Long>();
    return s;
  }
  
  @Override
  public void nextCycle(int schedId)
  {
    // Do nothing here. No periodic operation.
  }


  @Override
  public void processEvent(Address src, Object event)
  {
    Message m = (Message)event;

    DHTProtocol dht = (DHTProtocol) myNode().getProtocol(pid);
   
    Peer nextHop = null;

    int time = (int)(CommonState.getTime() - m.time);

    Stats.messages.add(time);

    System.out.print(log(m, dht.getPeerID()));

    switch (m.type)
    {
      case STORE:
        nextHop = dht.getNextHop(m.key);
        if (nextHop.equals(myPeer())) // reached destination
        {
          myStorage.put(m.key, m.value);

          System.out.println("  stored <"+Utils.pr(m.key)+","+m.value+">\n");
          Stats.hopsStore.add(m.hops);
          Stats.timeStore.add(time);

          // Send copies to replica peers
          m.hops++;
          m.type = Type.REPLICATE;
          for (Peer r: dht.getReplicaPeers(m.key))
            send(r.address, myPid(), m);

          nextHop = null; // do not propagate further
        }

        break;


      case LOOKUP:
        Long value = myStorage.get(m.key);

        if (value != null) // found
        {
          System.out.println("  found <"+Utils.pr(m.key)+","+value+">");
          Stats.hopsLookupSucc.add(m.hops);
          Stats.timeLookupSucc.add(time);
          nextHop = null; // do not propagate further
        }
        else
        {
          nextHop = dht.getNextHop(m.key);
          if (nextHop.equals(myPeer())) // reached destination
          {
            System.out.println("  no entry for key "+Utils.pr(m.key)+"\n");
            Stats.hopsLookupFail.add(m.hops);
            Stats.timeLookupFail.add(time);
            nextHop = null; // do not propagate further
          }
        }
        break;


        case REPLICATE:
          System.out.println("  replicated <"+Utils.pr(m.key)+","+m.value+">");
          myStorage.put(m.key, m.value);
          nextHop = null; // do not propagate further
          break;

        default:
          break;
      }

    if (nextHop != null)
    {
      if (src!=null)
        m.hops++;

      send(nextHop.address, myPid(), m);
    }

    System.out.println();
  }



  public void store(BigInteger key, long value)
  {
    Message msg = new Message();
    msg.type = Type.STORE;
    msg.key = key;
    msg.value = value;
    msg.origin = myPeer();
    msg.hops = 0;
    msg.time = CommonState.getTime();
    processEvent(null, msg);
  }



  public void lookup(BigInteger key)
  {
    Message msg = new Message();
    msg.type = Type.LOOKUP;
    msg.key = key;
    msg.origin = myPeer();
    msg.hops = 0;
    msg.time = CommonState.getTime();
    processEvent(null, msg);
  }



  private String log(Message m, BigInteger peerID)
  {
    String s = m.type == Type.LOOKUP ? "L" : "S";
    s += "   " + Utils.pr(((DHTPeer) m.origin).peerID);
    s += " -> " + Utils.pr(m.key);
    s += "   time " + CommonState.getTime();
    s += "   hop " + m.hops;
    s += ": " + Utils.pr(peerID);
    
    return s;
  }

  public void reset(){}
  
  	//for logging purposes
	public boolean haveKeyLocally(BigInteger _key){
		return myStorage.containsKey(_key); 
		}

  public boolean removeNeighbor(DHTPeer neighbor)
  {
    return false;
  }
}
