package kademlia;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Vector;

import common.DHTLogger;
import common.DHTNode;
import common.DHTPeer;
import peernet.config.Configuration;
import peernet.core.Control;
import peernet.core.Linkable;
import peernet.core.Network;
import peernet.core.Node;
import peernet.core.Peer;

public class InitKBuckets implements Control {
	private static final String PAR_PROTOCOL = "protocol";
	private static final String PAR_HIERARCHICAL = "hierarchical";
	int pid;
	boolean hierarchical;

	HashMap<Integer, ArrayList<DHTPeer>> alreadyInsertedNodes = new HashMap<Integer, ArrayList<DHTPeer>>();

	public InitKBuckets(String prefix) {
		pid = Configuration.getPid(prefix + "." + PAR_PROTOCOL);
		hierarchical = Configuration.getInt(prefix + "." + PAR_HIERARCHICAL) == 0 ? true : false;
		System.out.println("Hierarchical " + hierarchical);
		// change the for loop accordingly, e.g., 20 for 20 clusters, 10 if we have 10
		// clusters, etc.
		// TODO: track cluster num automatically
		for (int i = 0; i < 20; i++) {
			ArrayList<DHTPeer> list = new ArrayList<>();
			alreadyInsertedNodes.put(i, list);
		}
	}

	@Override
	public boolean execute() {

		int netSize = Network.size();
		
		Vector <Kademlia> activePeers =new Vector<Kademlia>(); //optimization to reduce time
		for (int j = 0; j < netSize; j++) { // start from 1 so that i dont have to check if (i == otherIndex)

			Node node = Network.get(j);
			Kademlia kademlia = (Kademlia) node.getProtocol(pid);

			if (!kademlia.peerProfile.isActive())
				continue; // for IPFS log-based churn
			
			activePeers.add(kademlia);
		}
		
		//loop the entire network
		for (int i = 0; i < activePeers.size(); i++) {
		
			Kademlia thisKademlia = activePeers.elementAt(i);

			if (i%10==0){
				DHTLogger.logInfo("", "Initializing K-Buckets for node " + (i + 1) + " of " + activePeers.size()+" active peers");
				}

			Peer thisPeer = thisKademlia.myPeer();
			int currentNodeClusterId = thisKademlia.getClusterID();
			ArrayList<Kademlia> peersFromLocalClusters = new ArrayList<Kademlia>(); // Create an ArrayList object
			ArrayList<Kademlia> peersFromRemoteClusters = new ArrayList<Kademlia>(); // Create an ArrayList object
			// (for each peer) to each peer
			for (int j = 1; j < activePeers.size(); j++) { // start from 1 so that i dont have to check if (i == otherIndex)
				int otherIndex = (i + j) % activePeers.size();
			//	DHTLogger.logInfo("", "checking node " + (otherIndex) + " of " + netSize);
				
				Kademlia otherKademlia = activePeers.elementAt(otherIndex);

				if (!otherKademlia.peerProfile.isActive())
					continue; // for IPFS log-based churn

				int otherNodeClusterId = otherKademlia.getClusterID();
				Peer otherPeer = otherKademlia.myPeer();
				// if peer belongs to the same cluster
				if (!hierarchical) {
//					DHTLogger.logDebug("initKBucket","Adding to KBucket "+((DHTPeer) otherPeer).peerID);
					thisKademlia.addToKBucket(otherPeer);
				} else if (currentNodeClusterId == otherNodeClusterId) {
					peersFromLocalClusters.add( otherKademlia);
//					DHTLogger.logDebug("initKBucket","Adding to KBucket "+((DHTPeer) otherPeer).peerID);

					thisKademlia.addToKBucket(otherPeer);
				} else { // or belongs to a remote cluster
					peersFromRemoteClusters.add( otherKademlia);
				}
				
				if (thisKademlia.bucketsAreFull()) {
					break;
				}
			}
			if (hierarchical) {
				boolean flag = false;
				// for peers from remote clusters
				for (int j = 0; j < peersFromRemoteClusters.size(); j++) {

					Kademlia otherKademlia = (Kademlia) peersFromRemoteClusters.get(j);
					Peer otherPeer = otherKademlia.myPeer();

					int prefixLen = Utils.prefixLenInBits(((DHTPeer) thisPeer).peerID, ((DHTPeer) otherPeer).peerID);
					// compare prefixLen with peers from local cluster
					for (int k = 0; k < peersFromLocalClusters.size(); k++) {
						Kademlia tempKademlia = (Kademlia) peersFromLocalClusters.get(k);
						Peer tempPeer = tempKademlia.myPeer();

						int prefixLen1 = Utils.prefixLenInBits(((DHTPeer) tempPeer).peerID,
								((DHTPeer) otherPeer).peerID);
						if (prefixLen1 > prefixLen) {
							flag = true;
							break;
						}
					}
					// if flag == false (prefix current w/ remote peer < prefix remote peer w/ all
					// local peers) and node is not inserted yet
					if (!flag && !alreadyInsertedNodes.get(currentNodeClusterId).contains(otherPeer)) {
						// counter++;
						alreadyInsertedNodes.get(currentNodeClusterId).add((DHTPeer) otherPeer);
//						DHTLogger.logDebug("initKBucket","Adding to KBucket "+((DHTPeer) otherPeer).peerID);
						thisKademlia.addToKBucket(otherPeer);
					}

					flag = false;
				}
			}
		}

		return false;
	}
}
