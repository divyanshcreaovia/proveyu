def solve(n, k):
    pos = 0                      # 0-based survivor among 1 person
    for size in range(2, n + 1):
        pos = (pos + k) % size
    return pos + 1
