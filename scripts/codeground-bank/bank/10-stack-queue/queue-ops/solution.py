from collections import deque


def solve(ops):
    q, out = deque(), []
    for x in ops:
        if x:
            q.append(x)
        else:
            out.append(q.popleft() if q else -1)
    return out
