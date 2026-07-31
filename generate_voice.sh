#!/bin/bash
set -e

VOICE="en-US-GuyNeural"
DIR="/home/ed/projects/spacex-simulator/app/src/main/assets/voice"
mkdir -p "$DIR"

gen() {
  echo -n "Generating $1... "
  edge-tts --voice "$VOICE" --rate=-3% --pitch=-15Hz --text "$2" --write-media "$DIR/$1.mp3" 2>/dev/null
  local dur=$(ffprobe -v quiet -show_entries format=duration -of csv=p=0 "$DIR/$1.mp3" 2>/dev/null)
  local sz=$(stat -c%s "$DIR/$1.mp3" 2>/dev/null)
  echo "done ${dur}s $((sz/1024))KB"
}

gen "intro" "Welcome to SpaceX Simulator! I am Elon, your puppet captain, and today we are going to Mars! Or we will explode trying. Either way, it will be content!"
gen "babble_1" "Mars! I cooome for you! The red planet has been my dream since I was a little kid reading science fiction in South Africa!"
gen "babble_2" "Look at those gravity wells! The planets are pulling us in like cosmic magnets! Just like how Twitter pulled me in and I could not escape!"
gen "babble_3" "We are making life multi-planetary, baby! This is not just a game, this is a simulation of the future of humanity!"
gen "babble_4" "Steer carefully around the asteroids! Each one of those rocks could end our mission in a rapid unscheduled disassembly!"
gen "babble_5" "I would like to die on Mars, just not on impact! So let us maybe avoid crashing into the surface at ten thousand kilometers per hour!"
gen "babble_6" "The gravity of these planets is bending spacetime itself! Albert Einstein would be proud of what we are doing here today!"
gen "babble_7" "Fuel is life out here in the vacuum of space! Grab those green fuel pods or we will be floating in the void forever like space junk!"
gen "babble_8" "Rocket go brrr! That is the technical term for thrust vectoring, by the way. I read it in a textbook once, maybe!"
gen "babble_9" "You know, Mars is actually really cold. Minus sixty degrees average. But do not worry, we will nuke it warm! Just kidding! Mostly!"
gen "babble_10" "Every asteroid we dodge is one step closer to making humanity a space-faring civilization! Also it is one step closer to me being king of Mars!"
gen "babble_11" "Look at the vector field! Those arrows show exactly how gravity is pulling our ship! Physics is beautiful when it is not killing you!"
gen "babble_12" "I sometimes tweet at three in the morning about stuff like this. Mars colonization, cyber trucks, dog coins. You know, the important things!"

gen "win_1" "Mars! We made it! I am basically a Martian now! I claim this planet in the name of memes and electric cars and humanity!"
gen "win_2" "We did it! Multi-planetary life achieved! This is the greatest day since the Cybertruck reveal! And that one did not even break!"

gen "crash_1" "Well, that was a rapid unscheduled disassembly! But do not worry, at SpaceX we learn from every explosion! Also that was expensive!"
gen "crash_2" "Boom! The rocket exploded! But hey, the footage is going to look amazing on the internet. Content is content, people!"
gen "crash_3" "We crashed! But you know what they say at SpaceX, if you are not crashing, you are not innovating hard enough! Or something like that!"

gen "fuel_1" "We are out of fuel! The tank is empty, the engine is dead, and we are floating in space! Should have charged at a Supercharger!"
gen "fuel_2" "Fuel depleted! I should have packed more snacks, and more rocket fuel! Mars will have to wait for the next launch window!"

echo "=== ALL DONE ==="
ls -la "$DIR/"
