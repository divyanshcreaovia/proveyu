def solve(nums, target):
    # bit s of reach is set when sum s can be made
    mask = (1 << (target + 1)) - 1
    reach = 1
    for x in nums:
        reach = (reach | (reach << x)) & mask
    return bool(reach >> target & 1)
