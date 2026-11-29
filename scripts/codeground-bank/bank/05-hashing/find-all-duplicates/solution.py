def solve(nums):
    seen = [False] * (len(nums) + 1)
    twice = []
    for v in nums:
        if seen[v]:
            twice.append(v)
        seen[v] = True
    twice.sort()
    return twice
