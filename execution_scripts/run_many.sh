#!/bin/bash

###
# the script performs experiments for diferent seeds (16, 17 or 18), cache sizes (o or 100000) and hierarchical modes (true or false).
# IMPORTANT: the script parses the results as soon as the experiment is completed and lod is erased.
###


reset && 
javac $(find src/ -name "*.java") -cp ./src:../PeerNet/bin -d bin && 
for seed in  16 17 18 ; do 
	for cache in 0 100000; do 
		for hier in 0; do  
			./go HKademlia.cfg HIERARCHICAL=${hier} CACHESIZE=${cache} SEED=${seed} A=1  > /tmp/10_bucketLRU_hier${hier}_cache${cache}_seed${seed}_a1 ; 
			
			##parse and erase log file for space economy 
			sleep 3;
			cd ./src/kademlia;
			./superParser.sh /tmp/10_bucketLRU_hier${hier}_cache${cache}_seed${seed}_a1 > /tmp/10_bucketLRU_hier${hier}_cache${cache}_seed${seed}_parsed_a1;
			rm /tmp/10_bucketLRU_hier${hier}_cache${cache}_seed${seed}_a1;
			cd ../../;
			
		done; 
	done; 
done
