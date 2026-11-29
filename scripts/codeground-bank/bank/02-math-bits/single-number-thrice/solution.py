def solve(nums):
    # ones / twos hold the bits seen 1 / 2 times (mod 3); Python's infinite two's complement keeps negatives right
    ones = twos = 0
    for x in nums:
        ones = (ones ^ x) & ~twos
        twos = (twos ^ x) & ~ones
    return ones
