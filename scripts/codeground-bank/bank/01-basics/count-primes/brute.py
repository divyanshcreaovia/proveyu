def solve(n):
    is_prime = [True] * (n + 1)
    count = 0
    for i in range(2, n + 1):
        if is_prime[i]:
            count += 1
            for j in range(2 * i, n + 1, i):
                is_prime[j] = False
    return count
