# Kademlia
This is an implementation of the Kademlia DHT. It is originally based on the open-source implementation of Kademlia 
for [PeerSim](http://peersim.sourceforge.net/). The implementation is extended to support hierarchical designs based on the Canon paradigm. 

The full presentation of the protocol design and evaluation is available at:<br>

[1] Yannis Thomas, at. al. Peer Clustering for the InterPlanetary File System. In Proceedings of the 2nd ACM SIGCOMM Workshop on Future of Internet Routing & Addressing (FIRA '23). Association for Computing Machinery, New York, NY, USA, 8–14. https://doi.org/10.1145/3607504.3609289<br>
[2] Yannis Thomas, at. al. Reducing the Latency of the InterPlanetary File System with Multi-Level DHTs and Probing. To appear in IEEE Transactions on Network and Service Management (TNSM).<br>


## Replicating the experiments of the TNSM paper
The HKademlia.cfg is used in the experiments. Use files in execution_scripts/ to perform different experiments. The scripts in this directory edit on-the-fly the HKademlia.cfg to simulate experiment setups.

# Compiling the examples
In order to compile the provided examples execute the following step.

## Step 1. Clone Peernet and this repository
From your working directory execute:

```bash
git clone https://github.com/PeerNet/PeerNet.git
git clone https://github.com/mmlab-aueb/MLDHT
```
## Step 2. Compile Peernet
From working directory execute:

```bash
javac $(find PeerNet/src/peernet -name "*.java") -cp ./PeerNet/src:./PeerNet/lib/djep-1.0.0.jar:./PeerNet/lib/jep-2.3.0.jar -d PeerNet/bin
```

## Step 3. Compile the examples
From working directory execute:

```bash
cd MLDHT
javac $(find src/ -name "*.java") -cp ./src:../PeerNet/bin -d bin
```

# contact
For questions, suggestions or requests contact:

Yannis Thomas -- thomasi@aueb.gr
George Xylomenos -- xgeorge@aueb.gr

