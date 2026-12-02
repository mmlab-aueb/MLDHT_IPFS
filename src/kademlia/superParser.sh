#!/bin/bash

# uses parser to display per period analytics
# $1 is full log file

#LOG_LINES=`cat $1 | wc -l`;
#myvar=$(expr ${LOG_LINES} / 10);
#echo "To split file in 10 subfiles paste command: $ split -l $myvar  $1 subfile" 
LUsPerPeriod=416667
echo "Splitting File every ${LUsPerPeriod} lookups/period"
#### find line numbers to split file
##LINES=`awk -v l=${LUsPerPeriod} 'BEGIN{cnt=0;}{if ($0 ~ /:APP::execute:/){cnt++; if (cnt==l){lines=lines" "NR-1" "; cnt=0;}} }END{print lines}' $1`
##echo "Found Lines "$LINES
#### split file
##FILESPrefix="/tmp/subfile"
##./split_file.sh $1 " ${LINES} " $FILESPrefix

# SPLIT FILE in one parse
rm /tmp/subfile_*
awk -v l=${LUsPerPeriod} 'BEGIN{cnt=0;subfcnt=100}{print $0 >> ("/tmp/subfile_"subfcnt);  if ($0 ~ /::APP::/){cnt++; if (cnt==l){lines=lines" "NR-1" "; cnt=0; subfcnt++;}} }END{print lines}' $1
# parse subfiles

FILES="/tmp/subfile_*"
#FILES=${FILESPrefix}"*"; ## list of files, e.g., /tmp/subfile1k*

for i in $FILES;  do echo $i ; ./parser.sh $i > ${i}_parsed; echo "Parsed file ${i}"; done

echo "True peer joins";
for i in $FILES;  do cat ${i}_parsed; done | grep "True joining peers" | awk '{print $4}' > /tmp/superparser_truefail
cat /tmp/superparser_truefail
rm /tmp/superparser_truefail

echo "True peer failures";
for i in $FILES;  do cat ${i}_parsed; done | grep "True failing peers" | awk '{print $4}' > /tmp/superparser_truefail
cat /tmp/superparser_truefail
rm /tmp/superparser_truefail

echo "True available sources";
for i in $FILES;  do cat ${i}_parsed; done | grep "True available sources " | awk '{print $5}' > /tmp/superparser_avail_sources
cat /tmp/superparser_avail_sources
rm /tmp/superparser_avail_sources

echo "Store Latency";
for i in $FILES;  do cat ${i}_parsed; done | grep "store latency" | grep store | awk '{print $4}' > /tmp/superparser_store_lat
cat /tmp/superparser_store_lat
rm /tmp/superparser_store_lat


echo "Store Hops";
for i in $FILES;  do cat ${i}_parsed; done | grep "store {" | grep store | awk '{print $3}' > /tmp/superparser_store_hops
cat /tmp/superparser_store_hops
rm /tmp/superparser_store_hops

echo "Store receivers";
for i in $FILES;  do cat ${i}_parsed; done | grep "store Destinations" | grep store | awk '{print $3}' > /tmp/superparser_store_dests
cat /tmp/superparser_store_dests
rm /tmp/superparser_store_dests

echo "Lookup Hops";
for i in $FILES;  do cat ${i}_parsed; done | grep "lookup (all)" | grep lookup | awk '{print $4}' > /tmp/superparser_lookup_hops
cat /tmp/superparser_lookup_hops
rm /tmp/superparser_lookup_hops

echo "Succesfull Lookup Hops";
for i in $FILES;  do cat ${i}_parsed; done | grep "lookup (successfull) {" | grep lookup | awk '{print $4}' > /tmp/superparser_success_lookup_hops
cat /tmp/superparser_success_lookup_hops
rm /tmp/superparser_success_lookup_hops

echo "failed Lookup Hops";
for i in $FILES;  do cat ${i}_parsed; done | grep "lookup (failed) {" | grep lookup | awk '{print $4}' > /tmp/superparser_failed_lookup_hops
cat /tmp/superparser_failed_lookup_hops
rm /tmp/superparser_failed_lookup_hops

#echo "Avg Suggsted peers";
#for i in $FILES;  do cat ${i}_parsed; done | grep "Suggested peers" |  awk '{print $4}' > /tmp/superparser_suggested_peers
#cat /tmp/superparser_suggested_peers
#rm /tmp/superparser_suggested_peers

echo "Store Latency"
for i in $FILES;  do cat ${i}_parsed; done | grep "store latency" | grep store | awk '{print $4}' > /tmp/superparser_store_latency
cat /tmp/superparser_store_latency
rm /tmp/superparser_store_latency

echo "Lookup_Latency"
for i in $FILES; do cat ${i}_parsed; done | grep "lookup latency" | grep lookup | awk '{print $5}' > /tmp/superparser_lookup_latency
cat /tmp/superparser_lookup_latency
rm /tmp/superparser_lookup_latency

echo "Num of lookups"
for i in $FILES;  do cat ${i}_parsed; done | grep "lookup (all" | grep lookup | awk '{print $6}' > /tmp/superparser_lookup_number
cat /tmp/superparser_lookup_number
rm /tmp/superparser_lookup_number

echo "NUm of successfull Lookups"
for i in $FILES;   do cat ${i}_parsed; done | grep "lookup (successfull) {" | grep lookup | awk '{print $6}' > /tmp/superparser_lookup_success_number
cat /tmp/superparser_lookup_success_number
rm /tmp/superparser_lookup_success_number

#echo "Kbuckets_size"
#for i in $FILES;   do cat ${i}_parsed; done | grep "KBuckets size"  | awk '{print $4}' > /tmp/superparser_kbuckets_size
#cat /tmp/superparser_kbuckets_size
#rm /tmp/superparser_kbuckets_size

echo "Inter-to-Intra store ratio"
for i in $FILES;   do cat ${i}_parsed; done | grep "Inter-to-Intra store ratio"  | awk '{print $5}' > /tmp/superparser_interTointraStore
cat /tmp/superparser_interTointraStore
rm /tmp/superparser_interTointraStore

echo "Inter-to-Intra lookup ratio"
for i in $FILES;   do cat ${i}_parsed; done | grep "Inter-to-Intra lookup ratio"  | awk '{print $5}' > /tmp/superparser_interTointraLook
cat /tmp/superparser_interTointraLook
rm /tmp/superparser_interTointraLook

echo "Caching"
for i in $FILES;   do cat ${i}_parsed; done | grep "(replica)"  | awk '{print $6}' > /tmp/superparser_replica
cat /tmp/superparser_replica
rm /tmp/superparser_replica


for keyword in PROBE_Requests PROBE_FAIURE_Detections KBucket_Refreshes; do

	echo "${keyword}"
	for i in $FILES;   do cat ${i}_parsed; done | grep "${keyword}"  | awk '{print $2}' > /tmp/superparser_${keyword}
	cat /tmp/superparser_${keyword}
	rm /tmp/superparser_${keyword}
done

