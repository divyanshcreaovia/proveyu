def solve(nums):
    n = len(nums)
    seen = [False] * n
    seen[0] = True
    stack = [0]
    while stack:
        i = stack.pop()
        for j in range(i + 1, min(n - 1, i + nums[i]) + 1):
            if not seen[j]:
                seen[j] = True
                stack.append(j)
    return seen[n - 1]
