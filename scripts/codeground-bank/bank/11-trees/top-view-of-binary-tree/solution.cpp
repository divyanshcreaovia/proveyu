// DFS in preorder: within one level, preorder visits nodes left to right, so the BFS-first node of a column is the one with
// the smallest (depth, preorder index).
map<int, tuple<int, int, int>> best;  // column -> (depth, preorder index, value)
int counter;

void dfs(TreeNode* n, int col, int depth) {
    if (!n) return;
    tuple<int, int, int> cur(depth, counter++, n->val);
    auto it = best.find(col);
    if (it == best.end() || cur < it->second) best[col] = cur;
    dfs(n->left, col - 1, depth + 1);
    dfs(n->right, col + 1, depth + 1);
}

vector<int> solve(TreeNode* root) {
    best.clear();
    counter = 0;
    dfs(root, 0, 0);
    vector<int> res;
    for (auto& kv : best) res.push_back(get<2>(kv.second));
    return res;
}
