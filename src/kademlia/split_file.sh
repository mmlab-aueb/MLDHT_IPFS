#!/bin/bash
INPUT_FILE=$1  # The input file
LINE_NUMBERS=( $2 ) # The given line numbers (array)
START=1                 # The offset to calculate lines
IDX=100                   # The index used in the name of generated files: file1, file2 ...
OUTPUT_FILE_PREFIX=$3

rm ${OUTPUT_FILE_PREFIX}*

for i in "${LINE_NUMBERS[@]}"
do
    # Extract the lines using the head and tail commands
    tail -n +$START "$INPUT_FILE" | head -n $(( i-START+1 )) > "${OUTPUT_FILE_PREFIX}$IDX.txt"
    echo "${OUTPUT_FILE_PREFIX}$IDX.txt from $START until $i";
    (( IDX++ ))
    START=$(( i+1 ))
done
# Extract the last given line - last line in the file
tail -n +$START "$INPUT_FILE" > "${OUTPUT_FILE_PREFIX}$IDX.txt"
echo "${OUTPUT_FILE_PREFIX}$IDX.txt from $START until END (last)";
