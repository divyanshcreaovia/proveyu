from collections import deque


def solve(coins, amount):
    # breadth-first search over the amounts reached so far: the first time we reach `amount` uses the fewest coins
    dist = {0: 0}
    q = deque([0])
    while q:
        a = q.popleft()
        if a == amount:
            return dist[a]
        for c in coins:
            b = a + c
            if b <= amount and b not in dist:
                dist[b] = dist[a] + 1
                q.append(b)
    return -1
