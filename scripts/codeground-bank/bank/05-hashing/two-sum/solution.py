def solve(nums, target):
    where = {}
    for j, v in enumerate(nums):
        i = where.get(target - v)
        if i is not None:
            return [i, j]
        if v not in where:
            where[v] = j
    return []
