#!/bin/bash
set -e

VOICE="en-US-GuyNeural"
DIR="/home/ed/projects/spacex-simulator/app/src/main/assets/voice"
mkdir -p "$DIR"

# Clear old clips
rm -f "$DIR"/*.mp3

gen() {
  echo -n "Generating $1... "
  edge-tts --voice "$VOICE" --rate=-5% --pitch=-20Hz --text "$2" --write-media "$DIR/$1.mp3" 2>/dev/null
  local sz=$(stat -c%s "$DIR/$1.mp3" 2>/dev/null || echo 0)
  echo "done $((sz/1024))KB"
}

# === INTRO ===
gen "intro" "Mars or Bust! I am Elon, your puppet captain. We will use actual gravitational slingshot physics to reach Mars. Or we will die trying! Newton's laws do not care about our feelings!"

# === BABBLES — scientific comedy ===
gen "babble_mars_come" "Mars! I cooome for you! The red planet! Four hundred million kilometers away in real life, but here it is just up there on the screen! Let us go colonize it!"
gen "babble_gravity_explain" "Listen to me! Isaac Newton figured out that every mass attracts every other mass! The force is proportional to mass divided by distance squared! This is literally high school physics and it is running on your phone right now!"
gen "babble_slingshot" "Gravity assists are incredible! We fly past a planet, steal a tiny bit of its orbital momentum, and fling ourselves faster toward Mars! It is like robbing a bank but the bank is a planet and the currency is velocity!"
gen "babble_tsiolkovsky" "Konstantin Tsiolkovsky! The Russian schoolteacher who invented rocket science in his living room! He said the struggle is between gravity and the rocket equation! Delta V equals exhaust velocity times the natural log of mass ratio! Beautiful!"
gen "babble_escape_vel" "Escape velocity from Earth is eleven point two kilometers per second! That is forty thousand kilometers per hour! We had to go that fast just to leave! And you complain about your commute!"
gen "babble_lightspeed" "Even at the speed of light, Mars is four to twenty four minutes away! And we are going significantly slower than light! We are going at a puppet on strings speed! But we will get there!"
gen "babble_orbital" "Orbit is just falling sideways so fast you keep missing the ground! That is literally it! You are perpetually falling and perpetually failing to hit anything! It is my entire life philosophy!"
gen "babble_relativity" "Einstein says gravity is not a force at all! It is the curvature of spacetime! The planets are sitting in a dent in the fabric of reality! And we are rolling around in that dent like a marble in a bowl! Physics is philosophy with math!"
gen "babble_asteroid_field" "Do not panic! The asteroid belt in real life is mostly empty space! The asteroids are millions of kilometers apart! Hollywood lied to you! But THESE asteroids are very close and they will kill us! So do panic!"
gen "babble_fuel_math" "Every gram of fuel we burn has to lift the fuel we have not burned yet! It is a recursive nightmare! This is why rockets are ninety percent fuel and ten percent everything else! Engineering is suffering!"
gen "babble_radiation" "Space radiation is no joke! Without a magnetic field, cosmic rays would scramble our DNA like eggs! Mars has no magnetic field! We would need to live underground! But the memes would be incredible!"
gen "babble_perseverance" "The Perseverance rover is up there right now! It has been driving around Mars for years! It is lonely! It is basically a robot dog on an entire planet! We should go say hi!"
gen "babble_time_dilation" "Time dilation! If we went fast enough, time would slow down for us! Einstein's special relativity! We could arrive at Mars younger than when we left! But our fuel bill would bankrupt a small nation!"
gen "babble_elon_tweet" "I just want everyone to know that I am live tweeting this mission! The internet will decide if we live or die! It is called decentralized risk management and it is the future of aerospace!"
gen "babble_hohmann" "A Hohmann transfer orbit is the most fuel efficient way to get to Mars! You do one burn, coast for months, do another burn! Simple! Except the timing has to be perfect or you miss Mars by millions of kilometers!"
gen "babble_quantum" "People ask me if quantum mechanics affects rocket flight! Technically yes! Everything is quantum! But for our purposes, Newtonian mechanics is close enough! We are not launching Schrodinger's cat!"

# === APPROACH EVENTS — triggered when near a planet ===
gen "approach_vesta" "Vesta dead ahead! It is the second largest object in the asteroid belt! Only five hundred twenty five kilometers across! We could fly around it in a weekend! Do not crash into it!"
gen "approach_ceres" "Ceres! The dwarf planet! It has water ice! It might have a subsurface ocean! It is basically a cosmic ice cube! Do not let it pull us in!"
gen "approach_eros" "Eros! A near Earth asteroid! It is shaped like a peanut! It is twenty two kilometers long! NASA landed on it once! We should not land on it at speed!"
gen "approach_mars" "Mars! I see it! The red planet! Olympus Mons is the tallest volcano in the solar system! Three times the height of Everest! Let us not crash into it at ten thousand kilometers per hour!"

# === SLINGSHOT — when you successfully gravity assist ===
gen "slingshot_1" "Yes! Gravity assist! We just stole momentum from that planet! Free energy! This is how Voyager visited four planets on one tank of fuel! Science is cheating and I love it!"
gen "slingshot_2" "Beautiful slingshot! We gained delta V without spending fuel! Newton's third law working in our favor for once! Take that, gravity!"
gen "slingshot_3" "Did you see that curve? That is orbital mechanics in action! We are basically a billiard ball bouncing off a planet! Except the planet does not move and we almost died!"

# === LOW FUEL ===
gen "low_fuel_1" "Fuel critical! The Tsiolkovsky equation is undefeated! We should have brought more! Or less mass! Or both! This is fine! Everything is fine!"
gen "low_fuel_2" "We are running on fumes! Literally! The tank is almost empty! Grab a fuel pod or we become a very expensive piece of space junk orbiting nothing!"

# === DEATH SCREENS — with real physics ===
gen "death_crash_1" "Rapid unscheduled disassembly! We hit that at full speed! The kinetic energy was one half mass times velocity squared! That is a lot of squared velocity! And now we are a debris field!"
gen "death_crash_2" "Boom! Newton's third law! Equal and opposite reaction! We hit the planet, the planet hit us, the planet won! It had more mass! Mass always wins!"
gen "death_crash_3" "Impact! At this speed the rocket experienced about fifty thousand Gs of deceleration! Human bodies tolerate about nine! So mathematically, we are now a paste! A heroic paste!"
gen "death_fuel_1" "Out of fuel! The rocket equation claims another victim! Tsiolkovsky warned us! We did not listen! Mars will be there in twenty six months! Maybe next launch window!"
gen "death_fuel_2" "No more thrust! We are now subject to pure orbital mechanics! A slave to gravity! We will drift forever in the void! At least the view is nice!"

# === WIN ===
gen "win_1" "Mars! We made it! Touchdown confirmed! I claim this planet in the name of science, memes, and electric cars! Humanity is now a multi planetary species! Sort of!"
gen "win_2" "We did it! The physics worked! Newton was right! Einstein was right! Tsiolkovsky was right! Everyone was right except the people who said we could not do it! Suck it, gravity!"

# === RANDOM EVENTS ===
gen "event_investors" "Wait! I am getting a call from the SpaceX investors! Everyone look professional! Sound professional! We are definitely not about to crash into an asteroid! This is all according to plan!"
gen "event_taco" "Important mission update! I have decided that when we get to Mars, the first thing we build is a taco stand! Priorities! You can not colonize a planet without tacos! It is basic logistics!"

echo "=== ALL DONE ==="
ls -la "$DIR/"
