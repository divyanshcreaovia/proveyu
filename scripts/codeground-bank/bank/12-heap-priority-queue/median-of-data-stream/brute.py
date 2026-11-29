def solve(nums):
    out = []
    for i in range(1, len(nums) + 1):
        a = sorted(nums[:i])
        out.append(a[(i - 1) // 2] + a[i // 2])
    return out
