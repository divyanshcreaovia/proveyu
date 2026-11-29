def solve(s, wordDict):
    memo = {}

    def can(i):  # can s[i:] be split? try every word that starts here
        if i == len(s):
            return True
        if i not in memo:
            memo[i] = any(s.startswith(w, i) and can(i + len(w)) for w in wordDict)
        return memo[i]

    return can(0)
