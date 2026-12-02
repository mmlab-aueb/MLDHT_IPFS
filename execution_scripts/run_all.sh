#!/bin/bash


### replace parameters with sed
#sed -i 's/^HIERARCHICAL.*/HIERARCHICAL 1/' HKademlia.cfg
#sed -i 's/^  periodicProbing.*/  periodicProbing false/' HKademlia.cfg

#reset && javac $(find src/ -name "*.java") -cp ./src:../PeerNet/bin -d bin && ./go HKademlia.cfg  > /tmp/kad_noprobbing_10Mrequests

sleep 60;

### replace parameters with sed
sed -i 's/^HIERARCHICAL.*/HIERARCHICAL 0/' HKademlia.cfg
sed -i 's/^  periodicProbing.*/  periodicProbing false/' HKademlia.cfg

#reset && javac $(find src/ -name "*.java") -cp ./src:../PeerNet/bin -d bin && ./go HKademlia.cfg  > /tmp/Hkad_noprobbing_10Mrequests

#sleep 60;

## replace parameters with sed
sed -i 's/^HIERARCHICAL.*/HIERARCHICAL 0/' HKademlia.cfg
#sed -i 's/^  periodicProbing.*/  periodicProbing true/' HKademlia.cfg


reset && javac $(find src/ -name "*.java") -cp ./src:../PeerNet/bin -d bin && ./go HKademlia.cfg  > /tmp/Hkad_probbing30min_12clusters

sleep 60;

### replace parameters with sed
#sed -i 's/^HIERARCHICAL.*/HIERARCHICAL 1/' HKademlia.cfg
##sed -i 's/^  periodicProbing.*/  periodicProbing true/' HKademlia.cfg

#reset && javac $(find src/ -name "*.java") -cp ./src:../PeerNet/bin -d bin && ./go HKademlia.cfg  > /tmp/kad_noprobbing_NOCHURN
