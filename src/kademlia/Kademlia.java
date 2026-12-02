package kademlia;

import java.lang.invoke.MethodHandles.Lookup;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Random;
import java.util.Set;
import java.util.Vector;

import common.DHTLogger;
import common.DHTPeer;
import common.PeerProfile;
import peernet.config.Configuration;
import peernet.core.CommonState;
import peernet.core.Engine;
import peernet.core.Network;
import peernet.core.Node;
import peernet.core.Peer;
import peernet.transport.Address;
import peernet.transport.RouterNetwork;

/**
 * This class builds upon KademliaCore class, namely, providing support for
 * PING/PONG messages
 */
public class Kademlia extends KademliaCore {

	HashSet<Peer> waitingPingResponse;
	HashSet<Peer> waitingProbeResponse;
	static DistanceComparator cmp;
	static int kademliaStoragePid;

	private static final String PAR_TIMEOUT = "timeout";
	private static final String PAR_PROBING = "periodicProbing";
	private static final String PAR_PROBING_PERIOD = "periodicProbingPeriod";
	private static final String PAR_KBUCKETREFRESHTIMELIMIT = "kbucketRefreshTimeLimit";
	public static long TIMEOUT;
	public static boolean PERIODIC_PROBING ;
	
	static int PROBING_INTERVAL = 100000; //miliseconds 
	static int PERIODIC_PROBING_PERIOD = 14400000; // milliseconds 
	static int KBUCKETREFRESHTIMELIMIT; // milliseconds 
	
	static long PROBE_COUNTER = 0;
	static long PROBE_FAILED_COUNTER = 0;

	
	enum Type {
		PING, PONG, FAILED_PING, PROBE_REQUEST, PROBE_RESPONSE, PROBE_FAILED
	}

	/**
	 * Fields of (Message type) messages exchanged by Kademlia peers
	 * 
	 * @author john
	 */
	static class Message {
		Type type;
		Peer origin;
		Peer oldPeer;
		Peer newPeer;
		int hops;
	}

	/**
	 * Constructor
	 * 
	 * @param prefix
	 */
	public Kademlia(String prefix) {
		super(prefix);

		cmp = new DistanceComparator();
		waitingPingResponse = new HashSet<>();
		waitingProbeResponse = new HashSet<>();

		kademliaStoragePid = Configuration.getPid(prefix + ".storage");		
		TIMEOUT = Configuration.getLong(prefix + "." + PAR_TIMEOUT);
		PERIODIC_PROBING = Configuration.getBoolean(prefix + "." + PAR_PROBING);
		PERIODIC_PROBING_PERIOD = Configuration.getInt(prefix + "." + PAR_PROBING_PERIOD);
		if (PERIODIC_PROBING_PERIOD == 0) {
			PERIODIC_PROBING = false;
		}
	
		KBUCKETREFRESHTIMELIMIT = Configuration.getInt(prefix + "." + PAR_KBUCKETREFRESHTIMELIMIT);
		
		System.out.println("Transport : "+Configuration.getString(prefix + "." + "transport"));
		System.out.println("KBucket Refresh Timer (s) : "+KBUCKETREFRESHTIMELIMIT);
		System.out.println("PERIODIC_PROBING "+PERIODIC_PROBING+" (period: "+PERIODIC_PROBING_PERIOD+" ms)");
		System.out.println("TIMEOUT "+TIMEOUT);
	}

	public Object clone() {
		Kademlia kad = (Kademlia) super.clone();
		kad.waitingPingResponse = (HashSet<Peer>) waitingPingResponse.clone();
		kad.waitingProbeResponse = (HashSet<Peer>) waitingProbeResponse.clone();
		return kad;
	}

	@Override
	public void nextCycle(int schedId) {
		// DIY churn implemented at node-level
		if (peerProfile.isActive() && !isInitialized) {
			artificialJoin();
			DHTLogger.logInfo(myNode().getIndex() + "","node is Joining");

		} else if (!peerProfile.isActive() && isInitialized) {
			DHTLogger.logInfo(myNode().getIndex() + "","node is leaving");
			
			cleanState();
			isInitialized = false;
		}
		
		Long now = CommonState.getTime();
		//check if Kbuckets have been idle for too long
		if (peerProfile.isActive() && isInitialized && now > 0) {
			/**
			 * Clean up idle KBuckets
			 */
			if (KBUCKETREFRESHTIMELIMIT !=0) { //disabled if set to 0!
				for (int k=0; k<buckets.length; k++) {
					//avoid empty buckets
					if (buckets[k].getNeighborsSize()==0) {
	//					DHTLogger.logDebug(myNode().getIndex() + "","RefreshKbuckets::Kbucket is empty, skipping");
						continue;
					}
					if (buckets[k].getLastTimeSearched()+ KBUCKETREFRESHTIMELIMIT*1000 < now ) {//kbucket has been idle for too long.. send a NODE SEARCH for a random ID in kbucket's range..
						DHTLogger.logInfo(myNode().getIndex() + "","buckets[k].getLastTimeSearched(): "+buckets[k].getLastTimeSearched());
						KademliaStorage st = (KademliaStorage) myNode().getProtocol(kademliaStoragePid);
						//Lookup for a random ID by getting the ID of a random peer in bucket and increasing it by one
						BigInteger randomID;
						Set<DHTPeer> peers = buckets[k].getNeighborsKeySetCopy();
					    int randomIndex = CommonState.r.nextInt(peers.size()); 
					    int i =0;
						for (DHTPeer p : peers) {
							if (i == randomIndex) {
								randomID = p.getPeerID().clearBit(k); //TODO verify ID is in the correct Kbucket range
								int res = Utils.prefixLenInBits(getPeerID(), randomID);
								assert (k == res): "Error: Random ID is not in the KBuckets range";
								st.lookupMaintenance(randomID);
								DHTLogger.logInfo(myNode().getIndex() + "","RefreshKbuckets::Initiated lookup for randomID "+randomID);
								break;
							}
							i++;
						}				
					}
				}
			}
			/**
			 * perform periodic probing
			 */
			if (PERIODIC_PROBING) {		
				if (now % PROBING_INTERVAL  == 0 ) { //every 100 seconds //TODO this assumes nextCycle = 0,1,2.. Make it more robust
					for (int i = 0; i < bits; i++) {//for every bucket
						Vector<DHTPeer> expiredPeers = buckets[i].getExpiredNodes(PERIODIC_PROBING_PERIOD);
						for (DHTPeer tempPeer : expiredPeers) {
							sendProbeRequest(tempPeer);
						}
					}
				}
				}
		}
			
	}
	
	/**
	 * Handle Peernet packets arrived at local node
	 */
	@Override
	public void processEvent(Address src, Object event) {
		if (!isInitialized)
			return;

		Message msg = (Message) event;

		switch (msg.type) {
		case PING:
			handlePing(msg);
			break;
		case PONG:
			handlePong(msg);
			break;
		case FAILED_PING:
			handleFailedPing(msg);
			break;
		case PROBE_REQUEST:
			handleProbeRequest(msg);
			break;
		case PROBE_RESPONSE:
			handleProbeResponse(msg);
			break;
		case PROBE_FAILED:
			handleProbeFailed(msg);
			break;

		default:
			break;
		}

	}
	
	/**
	 * remove node from bucket and clean state of pending probe
	 * @param msg
	 */
	private void handleProbeFailed(Message msg) {
		//if probe response was received and consumed the waiting state
		if (waitingProbeResponse.remove(msg.oldPeer) != true) {
			return;
		}
		DHTLogger.logDebug(myNode().getIndex() + "","Going to remove unresponsive peer " + ((DHTPeer) msg.oldPeer).peerID);

		//find bucket that peer belongs to
		int prefixLen = Utils.prefixLenInBits(getPeerID(), ((DHTPeer) msg.oldPeer).peerID);
		if (prefixLen == 128)
			prefixLen = prefixLen - 1;
//		buckets[prefixLen].remove(msg.oldPeer);
		removeNeighbor(msg.oldPeer);
		
		if(PROBE_FAILED_COUNTER++ %1000 == 0) {
			DHTLogger.logInfo(myNode().getIndex() + "","Cumulative PROBE_REQUEST that FAILED: " + PROBE_FAILED_COUNTER);
		}
	}

	/**
	 * cleans state of pending PROBE
	 * @param msg
	 */
	private void handleProbeResponse(Message msg) {
		DHTLogger.logDebug(myNode().getIndex() + "","Got probe response from  " + ((DHTPeer) msg.origin).peerID);

		DHTPeer peer = (DHTPeer) msg.origin;
		waitingProbeResponse.remove(peer);
		updateNeighborLastSeenTime(peer);

	}

	/* *
	 * Send probe msg to peer from keybucket
	 * @param temppeer
	 */
	private void sendProbeRequest(DHTPeer temppeer) {
			
		if (waitingProbeResponse.contains(temppeer)) {
			DHTLogger.logDebug(myNode().getIndex()+"","A probe is already pending for node: " + (temppeer).peerID+" . Skipping.");
			return;
		}

			// ((DHTPeer)oldPeer).peerID);
			Message brobeMsg = new Message();
			brobeMsg.type = Type.PROBE_REQUEST;
			brobeMsg.origin = myPeer();
			brobeMsg.oldPeer = temppeer;
			brobeMsg.hops = 0;

			waitingProbeResponse.add(temppeer);
			send(temppeer.address, myPid(), brobeMsg);
			
			Message _failedProbe = new Message();
			_failedProbe.type = Type.PROBE_FAILED;
			_failedProbe.origin = myPeer();
			_failedProbe.oldPeer = temppeer;
			_failedProbe.hops = 0;

			long delay = TIMEOUT;// + CommonState.r.nextLong(1000);
			schedule(delay, _failedProbe);
			DHTLogger.logDebug(myNode().getIndex() + "","Sent probe request to peer: " + temppeer.peerID);
			if(PROBE_COUNTER++ %100000 == 0) {
				DHTLogger.logInfo(myNode().getIndex() + "","Cumulative PROBE_REQUEST: " + PROBE_COUNTER);

			}
	}
	
	/**
	 * Sends back a ProbeResponse
	 * @param msg
	 */
	private void handleProbeRequest(Message msg) {
		Message rsp = new Message();
		rsp.type = Type.PROBE_RESPONSE;
		rsp.hops = msg.hops + 1;
		rsp.origin = myPeer();
		rsp.oldPeer = msg.oldPeer;
	
		send(msg.origin.address, myPid(), rsp);
	}
	

	/**
	 * artificial join. Finds bootstrapper node, initiates peer state (kBucket last user timestamp) and starts the join procedure
	 */
	public void artificialJoin() {
		boolean isHierarchical = KademliaStorage.isHierarchical();
		// find a node from the same cluster and use it as a bootstrapping node
		Peer bootstrapeer = null;
		//first try to find a node from the same cluster
		int bootStrIndex= InitIPFSlogs.getInitializedPeerFromSameCluster(this.getClusterID());
		if (bootStrIndex != -1) { //if found active peer from same cluster
			Node thisNode = Network.get(bootStrIndex);
			Kademlia thisKademlia = (Kademlia) thisNode.getProtocol(myPid());
			bootstrapeer = thisKademlia.myPeer();
		}
		else if(!isHierarchical){ //only for non-hierarchical
			//if cluster lookup did not help, then iterate the network 
			Random r= new Random (0); //TO DO: connect with experiment seed.
			int start = r.nextInt()%Network.size(); //start searching at random position
			int minLatency=InitIPFSlogs.MAX_LINK_LATENCY;
			int myIndex = myNode().getIndex();
			int pos;
			for (int i = 0; i < Network.size(); i++) {
				pos = (i+start)%Network.size();
				Node thisNode = Network.get(pos);
				Kademlia thisKademlia = (Kademlia) thisNode.getProtocol(myPid());
				if (!thisKademlia.peerProfile.isActive())
					continue;
				if (RouterNetwork.getLatency(myIndex, pos)<minLatency) {
					minLatency = RouterNetwork.getLatency(myIndex, pos);
					bootstrapeer = thisKademlia.myPeer();
					if (minLatency == InitIPFSlogs.MIN_LINK_LATENCY)
						break;
				}
			}
		}
		
		if (bootstrapeer == null) {
			DHTLogger.logDebug(myNode().getIndex() + "","seams like all nodes from cluster " + this.peerProfile.getLocationCode() + " are offline");
		} else {
//			DHTLogger.logDebug(myNode().getIndex() + "","joining node");
			for (int i=0;i<KBucket.capacity; i++) {
				buckets[i].refreshLastTimeSearchedTimer();
			}
			join(bootstrapeer);
			isInitialized = true;
		}
	}

	private void cleanState() {
//		DHTLogger.logDebug(myNode().getIndex() + "","cleaned state of node " + myNode().getIndex());
		waitingPingResponse.clear();
		waitingProbeResponse.clear();
		for (int i = 0; i < bits; i++)
			buckets[i].clear();;
		peersToBeAdded.clear();
		KademliaStorage st = (KademliaStorage) myNode().getProtocol(kademliaStoragePid);
		st.cleanState();
	}

	// a ping message is received, send a pong message
	private void handlePing(Message msg) {
		// Instantiate a response message
		Message rsp = new Message();

		rsp.type = Type.PONG;
		rsp.hops = msg.hops + 1;
		rsp.origin = myPeer();
		rsp.oldPeer = msg.oldPeer;
		rsp.newPeer = msg.newPeer;

		send(msg.origin.address, myPid(), rsp);
	}

	// pong message is received, thus the least recently node responded
	private void handlePong(Message msg) {
		// Instantiate a response message
		DHTLogger.logDebug(myNode().getIndex()+"","Received pong message from node: " + (((DHTPeer) msg.oldPeer).peerID));
		
		waitingPingResponse.remove(msg.oldPeer);
		updateNeighborLastSeenTime(msg.oldPeer);
	}

	// the least recently node failed to respond, hence it is evicted from the
	// KBucket and the new node is inserted at the tail
	private void handleFailedPing(Message msg) {
		if (waitingPingResponse.contains(msg.oldPeer)) {
			// System.out.print(log(msg));
			DHTLogger.logDebug(myNode().getIndex()+"","Failed to receive pong message from node: " + (((DHTPeer) msg.oldPeer).peerID));
			removeNeighbor(msg.oldPeer);
			DHTLogger.logDebug(myNode().getIndex()+"","Adding to KBucket: " + (((DHTPeer) msg.newPeer).peerID));
			addToKBucket(msg.newPeer);
		}

	}

	public void sendPingMsg(Peer oldPeer, Peer newPeer) {
		// System.out.println("\n Sending ping message to node: " +
		// ((DHTPeer)oldPeer).peerID);
		if (waitingPingResponse.contains(oldPeer)) {
			DHTLogger.logDebug(myNode().getIndex()+"","A ping is already pending for node: " + ((DHTPeer)oldPeer).peerID+" . Skipping.");
			return;
		}
		
		Message pingMsg = new Message();
		pingMsg.type = Type.PING;
		pingMsg.origin = myPeer();
		pingMsg.oldPeer = oldPeer;
		pingMsg.newPeer = newPeer;
		pingMsg.hops = 0;

		Message failedPing = new Message();
		failedPing.type = Type.FAILED_PING;
		failedPing.origin = myPeer();
		failedPing.oldPeer = oldPeer;
		failedPing.newPeer = newPeer;
		failedPing.hops = 0;

		waitingPingResponse.add(oldPeer);
		send(oldPeer.address, myPid(), pingMsg);

		long delay = TIMEOUT;// + CommonState.r.nextLong(1000);
		schedule(delay, failedPing);
		DHTLogger.logDebug(myNode().getIndex()+"","A ping sent to node: " + ((DHTPeer)oldPeer).peerID);
		
	}

	/**
	 * This method is called when a new peer is added in the topology (called by
	 * KademliaStorage.addneightbour()) TODO: this method should by moved to
	 * KademliaStorage.java but I dont think storage has anything to do with join..
	 * this is pure Kademlia process
	 * 
	 * @param bootstrapNode
	 */
	public void join(Peer bootstrapNode) {
		// the joining node adds the bootstrap node in the appropriate KBucket
		DHTLogger.logDebug(myNode().getIndex()+"", "Adding to KBucket "+((DHTPeer) bootstrapNode).peerID);
		addToKBucket(bootstrapNode);
		// the joining node performs a lookup of its own ID
		// cmp.setReference(getPeerID());
		KademliaStorage st = (KademliaStorage) myNode().getProtocol(kademliaStoragePid);
		st.join(getPeerID());
	}

	public String toString() {
		return "Kad " + getPeerID();
	}

	/**
	 * TODO: currently not used
	 */
	@Override
	public Peer getNextHop(BigInteger targetID) {
		assert false;
		return null;
	}

	/**
	 * TODO: currently not used
	 */
	@Override
	public ArrayList<Peer> getReplicaPeers(BigInteger targetID) {
		assert false;
		return null;
	}

	/**
	 * Class to estimate the XOR distance of two DHT ids *
	 */
	public class DistanceComparator implements Comparator<Peer> {
		private BigInteger referenceKey;

		public void setReference(BigInteger _referenceKey) {
			referenceKey = _referenceKey;
		}

		public int compare(Peer a, Peer b) {
			BigInteger distA = Utils.xorDistance(referenceKey, ((DHTPeer) a).peerID);
			BigInteger distB = Utils.xorDistance(referenceKey, ((DHTPeer) b).peerID);
			return distA.compareTo(distB);
		}
	}
	
		//for logging purposes
	public boolean haveKeyLocally(BigInteger _key){
		//return myStorage.containsKey(_key); 
		return false; 
		}


}
