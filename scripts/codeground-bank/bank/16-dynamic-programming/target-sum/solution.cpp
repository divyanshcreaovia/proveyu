// ways[v + S]: sign choices of the numbers so far with total v
int solve(vector<int>& nums, int target) {
    int S = 0;
    for (int x : nums) S += x;
    if (target > S || target < -S) return 0;
    vector<long long> ways(2 * S + 1, 0), next(2 * S + 1);
    ways[S] = 1;
    for (int x : nums) {
        fill(next.begin(), next.end(), 0);
        for (int v = 0; v <= 2 * S; v++) {
            if (!ways[v]) continue;
            if (v + x <= 2 * S) next[v + x] += ways[v];
            if (v - x >= 0) next[v - x] += ways[v];
        }
        swap(ways, next);
    }
    return (int)ways[target + S];
}
