package kademlia;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.Vector;

import common.DHTLogger;
import common.DHTNode;
import common.DHTPeer;
import common.DHTProtocol;
import common.PeerProfile;
import peernet.config.Configuration;
import peernet.core.CommonState;
import peernet.core.Linkable;
import peernet.core.Network;
import peernet.core.Peer;
import peernet.transport.RouterNetwork;


public abstract class KademliaCore extends DHTProtocol implements Linkable {
	private static final String PAR_BITS = "bits";
	private static final String PAR_A = "a";
	private static final String PAR_K = "k";
	private static final String PAR_replacementStrategy = "replacementStrategy";

	// Kademlia parameters
	public static int bits;
	public static int A;
	public static int K;

	protected KBucket[] buckets;
	
	static String replacementStrategy;
	
	protected Vector<BigInteger> peersToBeAdded; //keep peers that I sent PING (or other message) before I added them to KBuckets

		/*
	 * Returns the average RTT between local node and the peers in the KBucket
	 */
	public int getMeankBucketRTT() {
		int rtt=0;
		int peerCnt=0;
		int myId = (int) myNode().getID();
		for (int i = 0; i < bits; i++) {
			Set<DHTPeer> tmpPeers = (buckets[i].getNeighborsKeySet());
			//check these peers
			for (DHTPeer tmppeer : tmpPeers) {
				rtt+=RouterNetwork.getLatency(myId, (int) tmppeer.getID());
				peerCnt++;
				}
		}
		return rtt/peerCnt;
	}
	

	public KademliaCore(String prefix) {
		super(prefix);

		bits = Configuration.getInt(prefix + "." + PAR_BITS);
		A = Configuration.getInt(prefix + "." + PAR_A);
		K = Configuration.getInt(prefix + "." + PAR_K);
		replacementStrategy = Configuration.getString(prefix + "." + PAR_replacementStrategy);

		DHTLogger.logDebug("", "oreplacementStrategy "+replacementStrategy);

		// Set Utils arithmetic, to support bitwise operations
		Utils.setArithmetic(bits, 4);

		// Set buckets' capacity to K
		KBucket.capacity = K;

		peersToBeAdded = new Vector();
		buckets = new KBucket[bits];
		for (int i = 0; i < bits; i++)
			buckets[i] = new KBucket(replacementStrategy);
	}
	
	public int getPeerNumInBuckets() {
		int num = 0;
		for (int i=0;i<buckets.length; i++) {
			num+=buckets[i].getNeighborsSize();
		}
		return num;
	}
	
	
	/*
	 * Checks if buckets are full.. Used to speed up initialization 
	 */
	public boolean bucketsAreFull() {
		for (int i=0;i<buckets.length; i++) {
			if (buckets[i].getNeighborsSize()  < buckets[i].capacity)
				return false;
				
		}
		return true;
	}

	/**
	 * callback function when a new peer is inserted to the network
	 */
	public boolean addNeighbor(Peer otherPeer) {
		// int netsize = Network.size();
		// DHTLogger.logDebug("","netsize: " + netsize);
		setClusterID(((DHTPeer) otherPeer).getClusterId());
		DHTLogger.logDebug("",
				"The node with id: " + Utils.pr(getPeerID()) + " cluster id " + getClusterID() + " joins the network");
		// Utils.pr(((DHTPeer) otherPeer).peerID)
		DHTLogger.logDebug("", "other peer id " + Utils.pr(((DHTPeer) otherPeer).peerID) + " other peer cluster "
				+ ((DHTPeer) otherPeer).getClusterId());
		((Kademlia) this).join(otherPeer);

		return true;
	}

	/** 
	 * Method for adding peers to packet 
	 * @param otherPeer
	 * @return
	 */
	public boolean addToKBucket(Peer otherPeer) {
		int prefixLen = Utils.prefixLenInBits(getPeerID(), ((DHTPeer) otherPeer).peerID);
		if (prefixLen == 128)
			prefixLen = prefixLen - 1;
		buckets[prefixLen].add(otherPeer, this);
		DHTLogger.logDebug(myNode().getIndex()+"","Added \"for addition\" to KBucket "+prefixLen+" peer "+((DHTPeer) otherPeer).peerID+" kBucketsize: "+buckets[prefixLen].getNeighborsSize());

		if (peersToBeAdded.remove(((DHTPeer) otherPeer).peerID)) { //clean state
			DHTLogger.logDebug(myNode().getIndex()+"","Removed from peersToBeAdded "+((DHTPeer) otherPeer).peerID);
		}
		return true;
	}
	

	
	public void removeNeighbor(Peer otherPeer) {
		if (!isInitialized) {
			return;
		}
		
		int prefixLen = Utils.prefixLenInBits(getPeerID(), ((DHTPeer) otherPeer).peerID);
		if (prefixLen == 128)  // TODO: avoid hardcoded stuff!!
			prefixLen = prefixLen - 1;

		DHTLogger.logDebug(myNode().getIndex()+"", "Removing node with prefixLen "+prefixLen);
		DHTLogger.logDebug(myNode().getIndex()+"", "Removing node "+((DHTPeer) otherPeer).peerID);
		if (!isInitialized) {
			DHTLogger.logDebug(myNode().getIndex()+"", "Skipping, Node is inactive.");
			return;
		}
		buckets[prefixLen].remove(otherPeer);

	}

	public void updateNeighborLastSeenTime(Peer otherPeer) {
		int prefixLen = Utils.prefixLenInBits(getPeerID(), ((DHTPeer) otherPeer).peerID);
		if (prefixLen == 128) // TODO: avoid hardcoded stuff!!
			prefixLen = prefixLen - 1;
		buckets[prefixLen].updateLastSeenTime(otherPeer);
	}

	@Override
	public boolean contains(Peer otherPeer) {	
//		if (buckets[0] == null) {
//			System.out.println("KademliaCore::contains::This node ("+myNode().getIndex()+") is not active currently");
//			return false;
//		}
		int prefixLen = Utils.prefixLenInBits(getPeerID(), ((DHTPeer) otherPeer).peerID);
		if (prefixLen == 128)  // TODO: avoid hardcoded stuff!!
			prefixLen = prefixLen - 1;
		return buckets[prefixLen].contains(otherPeer);
	}

	/**
	 * Returns cumulative number of peers in all buckets
	 */
	@Override
	public int degree() {
		int size = 0;
		for (int i = 0; i < bits; i++)
			size += buckets[i].getNeighborsSize();
		
		return size;
	}

	/**
	 * Returns true if local node is the closest (to the target) compared to all nodes in buckets
	 */
	public boolean isClosestInCluster(BigInteger target) {
		boolean flag = true;

		Set<DHTPeer> tmpPeers = new HashSet<DHTPeer>();

		int myPrefixLen = Utils.prefixLenInBits(getPeerID(), target);

		int prefix_len = 0;//myPrefixLen;
		//add all peers to an ArrayList
		while (prefix_len < bits) {
			tmpPeers = (buckets[prefix_len].getNeighborsKeySet());
			//check these peers
			for (DHTPeer tmppeer : tmpPeers) {
				if (tmppeer.getClusterId() == getClusterID()) {
					int tmpPrefixLen = Utils.prefixLenInBits(tmppeer.peerID, target);
					if (tmpPrefixLen < myPrefixLen) {
						flag = false;
						return flag;
					}
				}
			}
			prefix_len++;
		}

		return flag;
	}

	/**
	 * Get the requested number of closest peers to a reference ID.
	 * 
	 * @param targetId
	 * @param howMany
	 * @return
	 */
	public Peer[] getClosestPeers(BigInteger targetId, int howMany) {
		// Used to collect candidates, sorted by distance to the targetId
		TreeMap<BigInteger, Peer> sortedCandidates = new TreeMap<>();

		// Find the bucket corresponding to the targetId
		int prefixLen = Utils.prefixLenInBits(getPeerID(), targetId);

		/*
		 * Add peers from buckets in this order: -> prefixLen -> prefixLen+1 ->
		 * prefixLen+2 -> ... -> BITS-1 -> prefixLen-1 -> prefixLen-2 -> ... -> 0
		 * 
		 * until at least the required number of peers have been collected.
		 */
		int index = prefixLen;
		int direction = +1;
		while (sortedCandidates.size() < howMany) {
			// if we reached the upper limit, reset and change direction
			if (index == bits) {
				index = prefixLen - 1;
				direction = -1;
			}

			// if we also reached the lower limit, there are no more neighbors
			if (index < 0)
				break;

			// Add all peers of this bucket to the sortedCandidates
			for (DHTPeer peer : buckets[index].getNeighborsKeySetCopy()) {
				sortedCandidates.put(Utils.xorDistance(peer.peerID, targetId), peer);
			}
//			buckets[index].refreshLastTimeSearchedTimer();
			index += direction;
		}

		int resultSize = Math.min(howMany, sortedCandidates.size());
		Peer[] result = new Peer[resultSize];

		// Now select the closest ones out of all candidates
		int i = 0;
		for (Peer p : sortedCandidates.values()) {
			result[i] = p;
			if (++i == howMany)
				break;
		}
		return result;
	}

	
	public Object clone() {
		KademliaCore kademliaCore = (KademliaCore) super.clone();

		kademliaCore.buckets = new KBucket[bits];
		for (int i = 0; i < bits; i++)
			kademliaCore.buckets[i] = new KBucket(replacementStrategy);
		
		kademliaCore.peersToBeAdded = new Vector();
		for (int i = 0; i < peersToBeAdded.size(); i++)
			kademliaCore.peersToBeAdded.add( peersToBeAdded.elementAt(i));
		kademliaCore.replacementStrategy = replacementStrategy;
		return kademliaCore;
	}

	public void printKBuckets() {
		DHTLogger.logDebug("", Arrays.toString(buckets));// buckets.toString();
	}

	@Override
	public void onKill() {
		// Do nothing. Ungraceful leaving
		DHTLogger.logDebug("","The peer with peerID: " + Utils.pr(getPeerID()) + " leaves the network" + " index: "
				+ myNode().getID());
	}

	@Override
	public Peer getNeighbor(int i) {
		assert false : "Not implemented";
		return null;
	}
}
