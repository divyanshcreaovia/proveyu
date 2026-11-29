def solve(target, position, speed):
    cars = sorted(zip(position, speed), reverse=True)
    fleets = 0
    lead_d, lead_s = 0, 1  # the arrival time of the fleet ahead is lead_d / lead_s
    for p, s in cars:
        d = target - p
        if d * lead_s > lead_d * s:  # arrives later than the fleet ahead: a new fleet
            fleets += 1
            lead_d, lead_s = d, s
    return fleets
