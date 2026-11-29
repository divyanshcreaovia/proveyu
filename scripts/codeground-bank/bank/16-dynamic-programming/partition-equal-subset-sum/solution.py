def solve(nums):
    total = sum(nums)
    if total % 2:
        return False
    half = total // 2
    mask = (1 << (half + 1)) - 1
    reach = 1  # bit s set: some subset sums to s
    for x in nums:
        reach = (reach | (reach << x)) & mask
    return bool(reach >> half & 1)
