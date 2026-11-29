int solve(vector<int>& nums) {
    long long first = -1, second = -1;
    for (int x : nums) {
        if (x > first) { second = first; first = x; }
        else if (x < first && x > second) second = x;
    }
    return (int)second;
}
