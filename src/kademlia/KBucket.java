package kademlia;

import java.util.*;
import java.util.Map.Entry;

import common.DHTLogger;
import common.DHTPeer;
import kademlia.KademliaStorage.MSG;
import peernet.core.CommonState;
import peernet.core.Peer;
import peernet.core.Protocol;
import peernet.transport.RouterNetwork;

public class KBucket {
	// Maximum bucket size
	static int capacity;
	String replacementStrategy; //TODO could also be static
	private Long lastTimeKBucketUsedMS; // in ms, helps in keeping clean the KBucket in case of being idle for long; timer is updated when a kbucket is searched for a node, see "getClosestPeers(..)"
	
	/* Stores <Peer,T> tuples, where T refers to the timestamp of the last message  received by Peer. */
	private LinkedHashMap<DHTPeer, Long> neighbors = new LinkedHashMap<DHTPeer, Long>(); // LinkedHashMap is used to guarantee the insertion order
	
	public KBucket(String strategy) {
		replacementStrategy = strategy;
		lastTimeKBucketUsedMS =  CommonState.getTime()+1000; //+1000 to avoid checking when exp has just started
	}
	
	public int getNeighborsSize() {
		return neighbors.size();
	}
		
	
	public void clear() {
		neighbors.clear();
	}
	
	/**
	 * return a vector of peers that last seen timestamp expired 
	 * @param timeout
	 * @return
	 */
	public Vector <DHTPeer> getExpiredNodes(int timeout){
		Vector <DHTPeer> expiredPeers = new Vector<DHTPeer>();
		
		for (DHTPeer tempPeer : neighbors.keySet()) {
			if ( neighbors.get(tempPeer) + timeout < CommonState.getTime() ) {
				expiredPeers.add(tempPeer);
			}
		}	
		return expiredPeers;
	}
	
	public Set<DHTPeer> getNeighborsKeySet() {
		 return neighbors.keySet();
	} 
	/*
	 */
	public Set<DHTPeer> getNeighborsKeySetCopy() {
		 Set<DHTPeer> copy = new HashSet<>(neighbors.keySet().size());
		    for (DHTPeer user: neighbors.keySet()) {
		        copy.add((DHTPeer) user.clone());
		    }		 
		    return copy;
	}
	
	/**
	 * Implement the Strategy design Pattern
	 * TODO: make strategies enums
	 * TODO: add the other strategies in the switch
	 * @param peer
	 * @param p
	 */
	public void add(Peer peer, Protocol p) {
		switch (replacementStrategy) {
			case "minLatency":
				addMinLatency(peer, p);
				break;
			case "paper":
				addPaper(peer, p);
				break;
			case "LRU":
				addLRU(peer, p);
				break;
			default:
				DHTLogger.logDebug("KBucket", "Unknown replacementStrategy "+replacementStrategy);
				assert (false);
		}
	}
	
	/**
	 * The new peer replaces the peer with the highest latency, if the first is closer than the latter
	 * @param peer
	 * @param p
	 */
	private void addMinLatency(Peer peer, Protocol p) {
		long lastSeenTime = CommonState.getTime();

		int maxLatency = 0;
		Peer maxLatencyPeer = peer;
		if (neighbors.size() < capacity) {
			neighbors.put((DHTPeer) peer, lastSeenTime);
		} else { // kbucket full
			// System.out.println("full");
			for (DHTPeer tempPeer : neighbors.keySet()) {
				if (RouterNetwork.getLatency(tempPeer.getCounter(), ((DHTPeer) p.myPeer()).getCounter()) > maxLatency) {
					maxLatency = RouterNetwork.getLatency(tempPeer.getCounter(), ((DHTPeer) p.myPeer()).getCounter());
					maxLatencyPeer = tempPeer;
				}
			}

			if (RouterNetwork.getLatency(((DHTPeer) peer).getCounter(), ((DHTPeer) p.myPeer()).getCounter()) < maxLatency) {
				neighbors.remove(maxLatencyPeer);
				neighbors.put((DHTPeer) peer, lastSeenTime);
			}else {
				DHTLogger.logDebug("KBUCKET", "Rejected peer due to latency: "+ ((DHTPeer) peer).peerID);
			}
			
		}
	}
	
	/**
	 * The new peer replaces the oldest peer in the bucket. New peer will be set to least recently seen even if its already in bucket
	 * @param peer
	 * @param p
	 */
	private void addLRU(Peer peer, Protocol p) {
		long lastSeenTime = CommonState.getTime();

		int maxLatency = 0;
		Peer maxLatencyPeer = peer;
		if (neighbors.size() < capacity) {
			if (contains(peer)) {
				//if node is already in, remove and re-add it to update linkedHashMap iteration order
				neighbors.remove(peer);				
			}
			neighbors.put((DHTPeer) peer, lastSeenTime);
		} else { // kbucket full
			// System.out.println("full");
			if (contains(peer)) {
				//if node is already in, remove and re-add it to update linkedHashMap iteration order
				neighbors.remove(peer);				
			}else {
				Iterator<Entry<DHTPeer, Long>> i = neighbors.entrySet().iterator(); // iterator of linkedHashMap is ordered based on insertion from oldest to newest
				neighbors.remove(i.next().getKey());
			}			
			neighbors.put((DHTPeer) peer, lastSeenTime);
		}
	}

	private void addRandom(Peer peer, Protocol p) {
		long lastSeenTime = CommonState.getTime();

		if (neighbors.size() < capacity) {
			neighbors.put((DHTPeer) peer, lastSeenTime); // add to the tail of the list
		} else { // kBucket is full
			int randomIndex = CommonState.r.nextInt(capacity+1);
			// System.out.println("random " + randomIndex);

			if (randomIndex == capacity) {
				// do nothing, the new node stays outside the buckets
			} else {
				int counter = 0;
				DHTPeer deleteKey = null;

				for (Map.Entry<DHTPeer, Long> entry : neighbors.entrySet()) {
					DHTPeer key = entry.getKey();
					if (counter == randomIndex) {
						deleteKey = key;
						break;
					}
					// neighbors.remove(key);
					counter++;
				}

				if (((DHTPeer) p.myPeer()).getClusterId() == deleteKey.getClusterId()) {
					neighbors.remove(deleteKey);
					neighbors.put((DHTPeer) peer, lastSeenTime);
				}
			}
		}
	}

	// keep the first K nodes, a node is erased only if its found to be unresponsive
	private void addPaper(Peer peer, Protocol p) {
		long lastSeenTime = CommonState.getTime();
		if (neighbors.size() < capacity) {// KBucket is not full
			neighbors.put((DHTPeer) peer, lastSeenTime); // add to the tail of the list
			// System.out.println("kbucket is not full");
		} 
		else // Kbucket is full
		{
			// System.out.println("The bucket is full");
			// find the least-recently heard node
			Set<Map.Entry<DHTPeer, Long>> valuesSet = neighbors.entrySet();

			List<Map.Entry<DHTPeer, Long>> valuesList = new ArrayList<>(valuesSet);

			Collections.sort(valuesList, Comparator.comparing(Map.Entry::getValue));

			neighbors.clear();

			for (Map.Entry<DHTPeer, Long> map : valuesList) {
				neighbors.put(map.getKey(), map.getValue());
			}

			DHTPeer firstPeer = (DHTPeer) neighbors.keySet().toArray()[0];
			// if neighbour was recently seen do not reping -- can cause problems with timeouts and state.
			if (neighbors.get(firstPeer) < CommonState.getTime() + ((Kademlia) p).TIMEOUT) {
				return;
			}
			((Kademlia) p).sendPingMsg(firstPeer, peer);
		}
		
	}

	// keep the last K inserted nodes
	private void addHInit(Peer peer, Protocol p) {
		long lastSeenTime = CommonState.getTime();
		if (neighbors.size() < capacity) {// KBucket is not full
			neighbors.put((DHTPeer) peer, lastSeenTime); // add to the tail of the list
			// System.out.println("kbucket is not full");
		}
	}

	// keep k/2 nodes from the same cluster and k/2 nodes from other clusters
	private void addHInitHalf(Peer peer, int clusterID, int otherClusterID, Protocol p) {
		long lastSeenTime = CommonState.getTime();

		int counterSameCluster = 0;
		int counterOtherCluster = 0;

		for (Map.Entry<DHTPeer, Long> entry : neighbors.entrySet()) {
			DHTPeer key = entry.getKey();
			if (key.getClusterId() == clusterID)
				counterSameCluster++;
			else
				counterOtherCluster++;
		}

		if (neighbors.size() < capacity) {// KBucket is not full
			if (clusterID == otherClusterID) {
				if (counterSameCluster < 10) {
					neighbors.put((DHTPeer) peer, lastSeenTime);
				}
			} else {
				if (counterOtherCluster < 10) {
					neighbors.put((DHTPeer) peer, lastSeenTime);
				}
			}
		}
		// else //Kbucket is full
		// System.out.println("The bucket is full");
		// find the least-recently heard node

	}

	/**
	 * Removes peer from this bucket.
	 */
	public void remove(Peer peer) {
		Long p = neighbors.remove(peer);
		assert (p!=null): "Could not find peer "+peer.toString();
		
	}

	/**
	 * Checks whether a peer is in this bucket.
	 * 
	 * @param peer Peer to check for
	 * @return true if peer is in bucket, false if not
	 */
	public boolean contains(Peer peer) {
		return neighbors.containsKey(peer);
	}

	public Object clone() throws CloneNotSupportedException {
		KBucket kb = (KBucket) super.clone();
		kb.neighbors = (LinkedHashMap<DHTPeer, Long>) neighbors.clone();
		kb.lastTimeKBucketUsedMS =  CommonState.getTime();
		return kb;
	}

	public String toString() {
		String s = new String();
		for (DHTPeer key : neighbors.keySet()) {
			s = s + " " + key.toString();
		}

		return s;// neighbors.toString();//s;
	}

	/**
	 * Updates the last time this peer was online/responsive.
	 */
	public void updateLastSeenTime(Peer peer) {
		assert (neighbors.containsKey(peer)): "Peer "+peer.getID()+" was not found in bucket. Perhaps timeout expired before response was received.";
		long newTime = CommonState.getTime();
		neighbors.put((DHTPeer) peer, newTime);
	}


	public void refreshLastTimeSearchedTimer() {
		lastTimeKBucketUsedMS = CommonState.getTime();
	}


	public Long getLastTimeSearched() {
		return lastTimeKBucketUsedMS;
	}
}
