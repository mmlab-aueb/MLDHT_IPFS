/*
 *
 */
package kademlia;

import java.math.BigInteger;
import java.util.*;

import common.DHTLogger;
import common.DHTPeer;
import common.StorageProtocol;
import peernet.config.Configuration;
import peernet.core.CommonState;
import peernet.core.Peer;
import peernet.core.Protocol;
import peernet.transport.Address;

public class KademliaStorage extends Protocol implements StorageProtocol {
	HashMap<Integer, Query> queries; // <QueryID, query>  
	static DistanceComparator cmp;
	static int kademliaPid;

	private static final String PAR_MAINTENANCE = "maintenance";
	private static final String PAR_HIERARCHICAL = "hierarchical";
	private static final String PAR_TIMEOUT = "timeout";
	private static final String PAR_CACHESIZE = "cacheSize";

	public static boolean maintenance;
	public static boolean hierarchical;
	public static long timeout;
	public static int cacheSize;

	private LinkedHashMap<BigInteger, Long> myStorage;
	private LinkedHashMap<BigInteger, Long> cacheStorage;
	
//	private LinkedHashMap<BigInteger, HashSet<Long> > peersInQueries;

	
	private long learned_from_response_counter; //counter of nodes learnt through received responses
	private long suggestion_counter; //counter of nodes included in suggestions

	int hops;
	int maxHops;

	enum QueryState {
		IN_PROGRESS, FOUND, NOT_FOUND
	};

	enum Type {
		STORE("STORE "), FIND_TO_STORE("FIND_S"), FIND_TO_LOOKUP("FIND_L"), FIND_TO_JOIN("FIND_J"),
		SUGGESTIONS("REPLY "), VALUE("VALUE "), TIMEOUT("TIMEOUT"), SUGGESTIONS_TO_JOIN("REPLY TO JOIN"),
		STORE_CACHE("CACHE");

		String label;

		Type(String label) {
			this.label = label;
		}

		public String toString() {
			return label;
		}
	}

	class MSG {
		Type type;
		int queryIndex;
		int hops;
		Peer origin;
	}

	class MSG_Find extends MSG {
		BigInteger key;
	}

	class MSG_Suggestions extends MSG {
		Peer[] suggestions;
		boolean isFromTimeOut;
	}

	class MSG_LookupResponse extends MSG {
		long value;
		boolean foundCached;
	}

	class MSG_Store extends MSG {
		BigInteger key;
		long value;
	}

	class MSG_Timeout extends MSG {
		Peer failedPeer;
	}

	public static int queryCounter=0;
	class Query {
		int id;
		BigInteger originID; // the id of the node that started the query
		BigInteger key;
		long value;
		Type type;
		boolean maintenance;

		HashSet<Peer> sentList;
		TreeSet<Peer> searchList;
		HashSet<Peer> waitingResponse;
		HashSet<Peer> failedPeers;
		int pendingRequests;
		QueryState state;
		Long starttime;

		public int intraCounter;

		public int interCounter;

		public Query() {
			sentList = new HashSet<>();
			searchList = new TreeSet<>(cmp);
			waitingResponse = new HashSet<>();
			failedPeers = new HashSet<>();
			pendingRequests = 0;
			starttime = CommonState.getTime();
			interCounter=0;
			intraCounter=0;
			id = queryCounter++;
			maintenance = false;
			queries.put(id, this);
		
		}



	}

	public static class DistanceComparator implements Comparator<Peer> {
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

	public KademliaStorage(String prefix) {
		super(prefix);

		maintenance = Configuration.getBoolean(prefix + "." + PAR_MAINTENANCE);
		hierarchical = Configuration.getInt(prefix + "." + PAR_HIERARCHICAL) == 0 ? true : false;
		System.out.println("KademliaStorage::hierarchical: " + hierarchical);

		cacheSize = Configuration.getInt(prefix + "." + PAR_CACHESIZE);
		System.out.println("cacheSize: " + cacheSize);
		timeout = Configuration.getLong(prefix + "." + PAR_TIMEOUT);
		queries = new HashMap<>();
		cmp = new DistanceComparator();
		kademliaPid = settings.getLinkable();

	}

	public KademliaStorage clone() {
		KademliaStorage s = (KademliaStorage) super.clone();
		s.myStorage = new LinkedHashMap<BigInteger, Long>();
		s.cacheStorage = new LinkedHashMap<BigInteger, Long>();
		s.queries = new HashMap<>();
//		s.peersInQueries = new LinkedHashMap<>();
//		s.timeOfLookupRequests = new LinkedHashMap<BigInteger, Long>();
//		s.timeOfStoreRequests = new LinkedHashMap<BigInteger, Long>();
		return s;
	}
	
	
	public void cleanState() {
		myStorage.clear();
		cacheStorage.clear();
		queries.clear();
//		for (BigInteger key : peersInQueries.keySet()) {
//			peersInQueries.get(key).clear();
//		}
//		peersInQueries.clear();
		
	}
	@Override
	public void nextCycle(int schedId) {
		// Do nothing here. No periodic operation.
	}

	@Override
	public void processEvent(Address src, Object event) {
		Kademlia kad = (Kademlia) myNode().getProtocol(kademliaPid);
		if (!kad.peerProfile.isActive()) {
			return;
		} // IPFS logs churn-based stuff
			// else System.out.println("KademliaStorage::processEvent::Node
			// "+myNode().getIndex()+" is active");
		/**
		 * 1. process the MAINTENANCE events, basically update the routing state upon
		 * every received message..(?)
		 */
		if (maintenance) {
			// if event is NOT a TIMEOUT
			if (((MSG) event).type != Type.TIMEOUT) {

				if (hierarchical) {
					// if sender is from local cluster
					if (((DHTPeer) ((MSG) event).origin).getClusterId() == ((DHTPeer) myPeer()).getClusterId()) {
						if (kad.contains(((MSG) event).origin)) {
							// DHTLogger.logDebug("", "The KBucket contains the peer");
							kad.updateNeighborLastSeenTime(((MSG) event).origin); //TODO: clean up code, this command is replicated 4 times in this function
						} else {
							DHTLogger.logDebug(myNode().getIndex() + "",
									"Adding to KBucket " + ((DHTPeer) ((MSG) event).origin).peerID+" learned_from_response kbuckets_size: "+kad.getPeerNumInBuckets());
							kad.addToKBucket(((MSG) event).origin); //TODO: unify the different instances of the same command in this function
							learned_from_response_counter++;
						}
					} else { // different cluster
						if (kad.contains(((MSG) event).origin)) {
							// DHTLogger.logDebug("", "The KBucket contains the peer");
							kad.updateNeighborLastSeenTime(((MSG) event).origin);
						} else {
							// check if i am the closest peer from my cluster to this node
							if (kad.isClosestInCluster(((DHTPeer) ((MSG) event).origin).peerID)) {
								DHTLogger.logDebug(myNode().getIndex() + "",
										"Adding to KBucket " + ((DHTPeer) ((MSG) event).origin).peerID+" learned_from_response kbuckets_size: "+kad.getPeerNumInBuckets());
								kad.addToKBucket(((MSG) event).origin);
								learned_from_response_counter++;
							}
							// else do nothing
						}
					}
				} else {

					if (kad.contains(((MSG) event).origin)) {
						// DHTLogger.logDebug("", "The KBucket contains the peer");
						kad.updateNeighborLastSeenTime(((MSG) event).origin);
					} else {
						DHTLogger.logDebug(myNode().getIndex() + "", "Adding to KBucket " + ((DHTPeer) ((MSG) event).origin).peerID+" learned_from_response kbuckets_size: "+kad.getPeerNumInBuckets());
						kad.addToKBucket(((MSG) event).origin);
						learned_from_response_counter++;
					}
				}
			} // if event IS a TIMEOUT
				// TODO: if event is a TIMEOUT do nothing?
		} // if (maintenance) end

		if (!(event instanceof MSG_Timeout)) {
			DHTLogger.logDebug(kad.myPeer().ID + "",
					" Received event " + event.toString() + " from " + ((DHTPeer) ((MSG) event).origin).getNodeIndex());// kad.getPeerID()));
		}

		/**
		 * 2. process the basic operation events: FIND, STORE, SUGGESTIONS, Value and
		 * TIMEOUT
		 */
		if (event instanceof MSG_Find) {
			handleLookup(src, (MSG_Find) event);
		} else if (event instanceof MSG_Suggestions) {
			handleSuggestions((MSG_Suggestions) event);
		} else if (event instanceof MSG_Store) {
			// DHTLogger.logDebug("", "key " + Utils.pr(((MSG_Store) event).key));
			handleStore((MSG_Store) event);
		} else if (event instanceof MSG_LookupResponse) {
			handleLookupResponse((MSG_LookupResponse) event);
		} else if (event instanceof MSG_Timeout) {
			handleTimeout((MSG_Timeout) event, kad);
		}
	}

	protected void handleTimeout(MSG_Timeout event, Kademlia kad) {
		Query q = queries.get(((MSG) event).queryIndex);
		if (q==null) {
			DHTLogger.logDebug(myNode().getIndex() + "", "Did not find local query ID: " + ((MSG) event).queryIndex+". Probably was just removed.");
			return;
		}
		cmp.setReference(q.key);
		Peer senderPeer = ((MSG_Timeout) event).failedPeer;
		// If i was waiting a msg from that node
		if (q.waitingResponse.contains(senderPeer)) {
			// corner case when the timeout concerns a new node, which is not added yet
			BigInteger peerID = ((DHTPeer) senderPeer).peerID;
			if (kad.peersToBeAdded.contains(peerID)) {
				DHTLogger.logDebug(myNode().getIndex() + "", "Failed peer has not been added yet: " + peerID);
				kad.peersToBeAdded.remove(peerID);
			} else {
				DHTLogger.logDebug(myNode().getIndex() + "", "kad.peersToBeAdded: " + kad.peersToBeAdded.toString());
				boolean existsInOtherQueryToo = false;
				// peer exists in more queries, hence can not remove it from kbucket yet
				// TODO: this function consumes ~30% of CPU.. :/
				for (Query tmpq : queries.values()){
					if (tmpq.waitingResponse.contains(senderPeer)) {
						existsInOtherQueryToo = true;
						break;
					}
				}
				if (!existsInOtherQueryToo) {
					DHTLogger.logDebug(myNode().getIndex() + "", "Removing failed peer: " + peerID);
					kad.removeNeighbor(senderPeer);
					DHTLogger.logDebug(kad.myPeer().ID + "", event.toString());// kad.getPeerID()));
				}
			}
			// call handle suggestion back
			MSG_Suggestions suggestions = new MSG_Suggestions();
			suggestions.type = Type.SUGGESTIONS;
			suggestions.queryIndex = ((MSG_Timeout) event).queryIndex;
			suggestions.hops = ((MSG_Timeout) event).hops;
			// set failedPeer as origin in order to remove him from waitingList
			suggestions.origin = ((MSG_Timeout) event).failedPeer;
			suggestions.suggestions = null;
			suggestions.isFromTimeOut = true;
			handleSuggestions(suggestions);
		}
	}

	//for logging purposes
	public boolean haveKeyLocally(BigInteger _key){
		return myStorage.containsKey(_key); 
		}

	/**
	 *  When I receive a FIND_TO_STORE or FIND_TO_LOOKUP message asking for nodes
	 * towards the target
	 * */
	protected void handleLookup(Address src, MSG_Find m) {
		Kademlia kad = (Kademlia) myNode().getProtocol(kademliaPid);

		// If this was a FIND_TO_LOOKUP and I have the value, send it to the requester!
		if (m.type == Type.FIND_TO_LOOKUP) {
			if (myStorage.containsKey(m.key) || ( cacheStorage.containsKey(m.key))) {
				MSG_LookupResponse response = new MSG_LookupResponse();
				response.type = Type.VALUE;
				response.queryIndex = m.queryIndex;
				response.value = (cacheStorage.containsKey(m.key)) ? cacheStorage.get(m.key) : myStorage.get(m.key);
				response.foundCached = (cacheStorage.containsKey(m.key)) ? true : false;
				// response.value = myStorage.get(m.key);
				response.hops = m.hops + 1;
				response.origin = kad.myPeer();
				send(src, myPid(), response);
				
				String cached="FROMSOURCE";
				if (response.foundCached) {
					cached="cached";
				}
				DHTLogger.logDebug(myNode().getIndex() + "", "LocallyStoredValue: "+m.key+" "+cached+" sent to "+src.toString()+" cachesize: "+cacheStorage.size());
				return;
			}
		}

		Query q = queries.get(m.queryIndex);
		// Otherwise, send back my closest-to-the-target node suggestions.
		MSG_Suggestions suggestions = new MSG_Suggestions();
		if (q!=null && q.type == Type.FIND_TO_JOIN) {
			suggestions.type = Type.SUGGESTIONS_TO_JOIN;
			DHTLogger.logDebug(myNode().getIndex() + "", "Got handle to JOIN: " + q.key);
		} else
		suggestions.type = Type.SUGGESTIONS;
		suggestions.queryIndex = m.queryIndex;
		suggestions.hops = m.hops + 1;
		suggestions.origin = kad.myPeer();
		suggestions.suggestions = kad.getClosestPeers(m.key, Kademlia.K);
		suggestions.isFromTimeOut = false;
		send(src, myPid(), suggestions);
		return;
	}

	/**
	 * Handles the reception of a MSG_Suggestions message, which is a response to a
	 * unresolved FIND_TO_STORE or FIND_TO_LOOKUP request The message contains the K
	 * closest-to-the-key neighbors of the sender.
	 */
	protected void handleSuggestions(MSG_Suggestions m) {
		Kademlia kad = (Kademlia) myNode().getProtocol(kademliaPid);

		Query q = queries.get(m.queryIndex);
		if (q==null) {
			DHTLogger.logDebug(myNode().getIndex() + "", "Did not find local query ID: " + m.queryIndex+". Probably was just removed.");
			return;
		}
		
		q.pendingRequests--;
		q.waitingResponse.remove(m.origin);

		// Add all suggestions to my search list (sorted by XOR distance)
		int counterSug = 0;
		cmp.setReference(q.key);
		if (!m.isFromTimeOut) {
			for (Peer p : m.suggestions) {
				if (!p.equals(myPeer()) && !q.failedPeers.contains(p)) {
					q.searchList.add(p);
					counterSug++;
				}
			}
			DHTLogger.logDebug(myNode().getIndex() + "",
					"Peers suggested " + m.suggestions.length+" (suggestion_counter)");
			DHTLogger.logDebug(myNode().getIndex() + "",
					"Added : " + counterSug + " peers to suggestions, q.searchList.size(): " + q.searchList.size());
		} else {
			q.failedPeers.add(m.origin);
			q.searchList.remove(m.origin);
		}

		if (!m.isFromTimeOut) {
			hops = m.hops;

			// DHTLogger.logDebug("", hops);
		} else {
			hops = maxHops;
		}

		maxHops = (maxHops > m.hops) ? maxHops : m.hops;
		/*
		 * Iterate searchList in ascending distance order. Send to (up to A) nodes I
		 * have not sent to before. If I have already sent to the closest K nodes, I'm
		 * done.
		 */
		MSG_Find msg = new MSG_Find();
		msg.type = q.type;
		msg.key = q.key;
		msg.queryIndex = q.id;
		if (m.isFromTimeOut) {
			msg.hops = hops;
		} else {
			msg.hops = m.hops + 1;
		}

		msg.origin = kad.myPeer();

		int sentOverallCounter = 0;
		int sentInParallelCounter = 0;
		for (Peer p : q.searchList) {
			// If I haven't sent to this peer before, do it now!
			if (!q.sentList.contains(p)) {
				q.pendingRequests++;
				q.waitingResponse.add(p);
				q.sentList.add(p);
				// DHTLogger.logDebug("", msg.type);

				if (((DHTPeer) p).getClusterId()== ((DHTPeer) myPeer()).getClusterId())
					q.intraCounter++;
				else
					q.interCounter++;

				send(p.address, myPid(), msg);
				DHTLogger.logDebug(myNode().getIndex() + "", "Sending to peer " + ((DHTPeer) p).peerID
						+ " sent/allknown: " + q.sentList.size() + "/" + q.searchList.size());
				kad.peersToBeAdded.add(((DHTPeer) p).peerID);
				//DHTLogger.logDebug(myNode().getIndex() + "", "kad.peersToBeAdded: " + kad.peersToBeAdded.toString()); // warning: toString() consumes ~10% of CPU time

				timeOut(p, msg);
				if (++sentInParallelCounter >= Kademlia.A) {
					break;
				}
			}
			// If I have sent to all K closest peers, break out; searchList contains peers ordered by distance (for this content id)
			if (++sentOverallCounter == Kademlia.K) {
				break;
			}
		}
		
		//optimization: given that treeset is ordered and I need to ask only the k-closest (that is first) peers in the treeset, I prune down its size to reduce cost
		//while (q.searchList.size() > Kademlia.K) {
			//q.searchList.remove(q.searchList.last());
		//}
		DHTLogger.logDebug(myNode().getIndex() + "",
				"q.pendingRequests: " + q.pendingRequests + " q.waitingResponse: " + q.waitingResponse.size());
		Iterator<Peer> it = q.waitingResponse.iterator();
		while (it.hasNext()) {
			DHTLogger.logDebug(myNode().getIndex() + "", "Waiting response from: " + ((DHTPeer) it.next()).peerID);
		}
		// If searching the network finished
		// then handle the message based on the previous sent request type;
		// this message is a response to an unsuccessful FIND request of the following 3
		// message types:
		if (q.pendingRequests == 0 && q.waitingResponse.size() == 0) {
			switch (q.type) {
			case FIND_TO_LOOKUP:
				if (q.state == QueryState.IN_PROGRESS) {
					q.state = QueryState.NOT_FOUND;
//					Long time = CommonState.getTime() - timeOfLookupRequests.get(q.key);
					Long time = CommonState.getTime() - q.starttime;
					
					if (!q.maintenance){  // dont print logs if this is maintenance query
						DHTLogger.logInfo(myNode().getIndex() + "",
								"LookupResult: key " + (q.key) + " NOT_FOUND hops: " + m.hops / 2 + " time: " + time+ " inter "+q.interCounter+" intra "+q.intraCounter+" queryId: "+q.id+"\n");
					}
//					timeOfLookupRequests.remove(q.key);
					queries.remove(q.id);
				}
				break;

			case FIND_TO_JOIN:
				int  sentJOINCounter = 0;
				if (m.isFromTimeOut)
					DHTLogger.logDebug("", "JOIN, hops: " + hops / 2);
				else
					DHTLogger.logDebug("", "JOIN, hops: " + m.hops / 2);
				
				for (Peer p : q.searchList) {
					DHTLogger.logDebug(myNode().getIndex() + "",
							"Adding to KBucket " + ((DHTPeer) p).peerID + " for FIND_TO_JOIN");
					kad.addToKBucket(p);
					if (++sentJOINCounter == Kademlia.K)
						break;
				}
				queries.remove(q.id);
//				DHTLogger.logDebug(myNode().getIndex()+"", "Initialized KBucket");
				break;

			case FIND_TO_STORE:
				MSG_Store st = new MSG_Store();
				st.type = Type.STORE;
				st.key = q.key;
				st.value = q.value;
				if (m.isFromTimeOut)
					st.hops = hops + 1;
				else
					st.hops = maxHops + 1;
				// st.hops = m.hops + 1;
				st.origin = kad.myPeer();
				st.queryIndex = q.id;

				sentOverallCounter = 0;

				Long time = CommonState.getTime() - q.starttime;
//				Long time = CommonState.getTime() - timeOfStoreRequests.get(q.key);

				for (Peer p : q.searchList) {
					// count1++;
					// DHTLogger.logDebug("", Utils.pr(((DHTPeer)p).peerID));
					send(p.address, myPid(), st);
					if (++sentOverallCounter == Kademlia.K)
						break;
				}
				DHTLogger.logInfo(myNode().getIndex() + "",
						"StoreResult: Sent store request <" + (q.key) + "," + q.value + "> to " + sentOverallCounter
								+ " destination_peers hops: " + ((m.hops - 1) / 2 + 1) + " time: " + time
								+ " intercounter " + q.interCounter + " intracounter " + q.intraCounter + "\n");
//				timeOfStoreRequests.remove(q.key);
//				}
				queries.remove(q.id);
				break;

			default:
				assert false;
				break;
			}
		}
	}

	void timeOut(Peer peer, MSG msg) {
		Kademlia kad = (Kademlia) myNode().getProtocol(kademliaPid);

		MSG_Timeout timeoutMsg = new MSG_Timeout();
		timeoutMsg.type = Type.TIMEOUT;
		timeoutMsg.origin = kad.myPeer();
		timeoutMsg.failedPeer = peer;
		timeoutMsg.hops = msg.hops;
		timeoutMsg.queryIndex = msg.queryIndex;

		long delay = timeout; // 2000
		DHTLogger.logDebug(myNode().getIndex() + "", "Adding timer for peer: " + ((DHTPeer) peer).peerID);
		schedule(delay, timeoutMsg);
	}

	/**
	 * Handles the reception of a MSG_Store message, which sends me a <key,value>
	 * tuple to store in my local storage.
	 */
	protected void handleStore(MSG_Store m) {
		Kademlia kad = (Kademlia) myNode().getProtocol(kademliaPid);

		if (m.type == Type.STORE_CACHE) {
			DHTLogger.logDebug(myNode().getIndex() + "", "Got STORE_CACHE request " + m.key);
			// if cache is full remove one item.
			if (cacheStorage.size() == cacheSize) {
				Set<BigInteger> keys = cacheStorage.keySet();
				for (BigInteger key : keys) {
					cacheStorage.remove(key);
					break;
				}
			}
			cacheStorage.put(m.key, m.value);
			DHTLogger.logDebug(myNode().getIndex() + "", "Received cache request "+m.key);
		} else {
			DHTLogger.logDebug(myNode().getIndex() + "", "Received store request "+m.key);
			myStorage.put(m.key, m.value);
		}
	}

	/**
	 * Handles the reception of a MSG_Value message, which returns the value for the
	 * key I have been looking for.
	 */
	protected void handleLookupResponse(MSG_LookupResponse m) {
		Query q = queries.get(m.queryIndex);
		if (q==null) {
			DHTLogger.logDebug(myNode().getIndex() + "", "Did not find local query ID: " + m.queryIndex+". Probably was just removed.");
			return;
		}
		
		q.pendingRequests--;
		q.waitingResponse.remove(m.origin);
		
		if (q.maintenance) return; // dont print logs if this is maintenance query


		if (q.state == QueryState.IN_PROGRESS) {
			// DHTLogger.logDebug("", "intercounter " + InterCounter + " intracounter " +
			// IntraCounter);
			Kademlia kad = (Kademlia) myNode().getProtocol(kademliaPid);
			Long time = CommonState.getTime() - q.starttime;
			String cacheStr = m.foundCached ? "CACHED" : "FROMSOURCE";
			DHTLogger.logInfo(myNode().getIndex() + "", "LookupResult: key " + (q.key) + " FOUND hops: " + (m.hops / 2) + " time: " + time + " " + cacheStr + " inter "+q.interCounter+" intra "+q.intraCounter+" queryId: "+q.id+"\n");

			assert (time > 0);

			if (cacheSize > 0) {
				// send it to the peer that is responsible for this item in this cluster
				MSG_Store st = new MSG_Store();
				st.type = Type.STORE_CACHE;
				st.key = q.key;
				st.value = m.value;
				st.hops = m.hops + 1;
				st.origin = kad.myPeer();
				st.queryIndex = q.id;

				if (hierarchical) {
					Peer[] rvpPeer = kad.getClosestPeers(q.key, 1);

					if (((DHTPeer) rvpPeer[0]).getClusterId() != ((DHTPeer) myPeer()).getClusterId()) {
						DHTLogger.logDebug(myNode().getIndex() + "", "different cluster");
					}
					send(rvpPeer[0].address, myPid(), st);
					DHTLogger.logDebug(myNode().getIndex() + "",  (q.key) + " sent cache request to RV peer "+ rvpPeer[0].getID()+" \n");
				}else {
					// cache content to the peer in the k-bucket that is the closest to the ID but does not have content
					Peer [] prs = kad.getClosestPeers(q.key, 2);
					DHTPeer dstPeer = ((DHTPeer) prs[0]);
					if (dstPeer != null) {
						if (dstPeer.getPeerID() == q.originID && prs[1] != null ) {
							dstPeer = ((DHTPeer) prs[1]);
						}
						send(dstPeer.address, myPid(), st);
						DHTLogger.logDebug(myNode().getIndex() + "",  (q.key) + " sent cache request to closest-to-the-key peer "+ dstPeer.getID()+" ("+dstPeer.getPeerID()+") original content found at "+q.originID+" \n");
					}
				}
				// add to local cache
				if (cacheStorage.size() == cacheSize) {
					Set<BigInteger> keys = cacheStorage.keySet();
					for (BigInteger key : keys) {
						cacheStorage.remove(key);
						break;
					}
				}
				DHTLogger.logDebug(myNode().getIndex() + "", "Cached content locally "+q.key+" cache size: "+cacheStorage.size());
				cacheStorage.put(q.key, m.value);
			}
			q.state = QueryState.FOUND;
			queries.remove(q.id); //clean state to scale up simulation

		}
		return;
	}

	/**
	 * Request coming from this node. Can also be a refresh/cleanup Lookup if kbuckets have been idle for too long
	 */
	private void handleLocalRequest(Query q) {

		maxHops = 0;
		Kademlia kad = (Kademlia) myNode().getProtocol(kademliaPid);

		// Set the origin peerID in the query for printing log messages
		q.originID = kad.getPeerID();
		q.state = QueryState.IN_PROGRESS;

		// Get A peers closest to the key (typically A=3)
		Peer[] aClosestPeers = kad.getClosestPeers(q.key, Kademlia.A);

		// Create message to send
		MSG_Find msg = new MSG_Find();
		msg.type = q.type;
		msg.key = q.key;
		msg.hops = 1;
		msg.queryIndex = q.id;
		msg.origin = kad.myPeer();

		// Forward msg to all A peers
		// and add them to my search list & sent list
		cmp.setReference(q.key);
		for (Peer p : aClosestPeers) {
			if (((DHTPeer) p).getClusterId() == ((DHTPeer) myPeer()).getClusterId())
				q.intraCounter++;
			else
				q.interCounter++;
			q.searchList.add(p);
			q.sentList.add(p);
			q.waitingResponse.add(p);
			q.pendingRequests++;
			send(p.address, myPid(), msg);
			DHTLogger.logDebug(myNode().getIndex() + "",
					" sending request to node " + ((DHTPeer) p).getNodeIndex() + " " + ((DHTPeer) p).peerID);
			timeOut(p, msg);
			//update last time used for the KBucket
			int myPrefixLen = Utils.prefixLenInBits(kad.getPeerID(), q.key);
			if (myPrefixLen!=kad.buckets.length) { // during join I lookup my ownID
				kad.buckets[myPrefixLen].refreshLastTimeSearchedTimer();
			}
		}
		if (aClosestPeers.length == 0) {
			//TODO print a corresponding message for consistency
			// could happen when even bootstrapper fails
			DHTLogger.logWarning(myNode().getIndex() + "",
					"key " + (q.key) + " FAILED_REQ hops: 0 time: 0 EMPTY_BUCKET.\n");
			// execute join again
			kad.artificialJoin();
		}
		
		
		// Reset it to null, so that it throws an exception
		// if not explicitly set in the future.
		cmp.setReference(null);
		
		
		
	}

	public void store(BigInteger key, long value) {
		DHTLogger.logDebug(myNode().getIndex() + "", "Got STORE_REQ " + key);
		Kademlia kad = (Kademlia) myNode().getProtocol(kademliaPid);
		// check if there s a pending query
		for (Query tmpq : queries.values()){
			if (tmpq.key == key) {
				// there's a pending query, supress query
				DHTLogger.logDebug(myNode().getIndex() + "",
						"Pending request for the content exists. SUPRESSING request.");
				return;
			}
		}
		Query q = new Query();
		q.key = key;
		q.value = value;
		q.type = Type.FIND_TO_STORE;

//		System.out.println("Going to remove "+q.key+" from timeOfStoreRequests map");
//		timeOfStoreRequests.put(q.key, CommonState.getTime());
		handleLocalRequest(q);
		
		
		
		//log mean kBUCKET RTT
		//DHTLogger.logInfo(myNode().getIndex() + "", "Avg kbucket RTT is " + kad.getMeankBucketRTT());
	}
	
	public void lookupMaintenance(BigInteger key) {
		
//			timeOfLookupRequests.put(key, CommonState.getTime());
			Query q = new Query();
			q.key = key;
			q.type = Type.FIND_TO_LOOKUP;
			q.maintenance = true;

			handleLocalRequest(q);
	

	}
	
	

	public void lookup(BigInteger key) {
		DHTLogger.logDebug(myNode().getIndex() + "", "Got LOOKUP_REQ  " + key);

		if (myStorage.containsKey(key) || cacheStorage.containsKey(key)) {
			String cachestr = "FROMSOURCE";
			if (cacheStorage.containsKey(key))
				cachestr = "CACHED";
			DHTLogger.logInfo(myNode().getIndex() + "",
					"LookupResult: key " + (key) + " FOUND hops: 0 time: 0  " + cachestr + " \n");
		} else {
			// check if there s a pending query for the same key
			for (Query tmpq : queries.values()){
				if (tmpq.key == key ) {
					DHTLogger.logDebug(myNode().getIndex() + "", "Pending request for the content exists. SUPRESSING request.");
					return;
//					}
				}
			}
//			timeOfLookupRequests.put(key, CommonState.getTime());
			Query q = new Query();
			q.key = key;
			q.type = Type.FIND_TO_LOOKUP;

			handleLocalRequest(q);
		}

	}

	public void join(BigInteger key) {
		Query q = new Query();
		q.key = key;
		q.type = Type.FIND_TO_JOIN;

		handleLocalRequest(q);
		DHTLogger.logDebug(myNode().getIndex() + "", "Node is joining");
	}

	public void reset() {
		queries.clear();
	}

	public static boolean isHierarchical() {
		// TODO Auto-generated method stub
		return hierarchical;
	}

}
