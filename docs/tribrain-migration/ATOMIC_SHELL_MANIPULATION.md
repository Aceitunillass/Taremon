# Atomic shell manipulation — production fix candidate

sceneManipulate previously moved/rotated the prop before checking occupant clearance. An occupant rejection could leave a free partial prop displacement with no energy payment. Validate both target bounds before mutating either object, then move the pair and pay the unchanged one-energy cost. No collision restriction or balance value changes. A blocked-pair GameTest asserts rejection preserves both positions, energy and ownership. Validation pending; this fix alone is not claimed to resolve the successful-play fixture.
