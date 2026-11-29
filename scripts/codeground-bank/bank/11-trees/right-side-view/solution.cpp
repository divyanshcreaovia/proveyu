void dfs(TreeNode* n, int depth, vector<int>& res) {
    if (!n) return;
    if (depth == (int)res.size()) res.push_back(n->val);   // the first node of this depth seen right-first
    dfs(n->right, depth + 1, res);
    dfs(n->left, depth + 1, res);
}

vector<int> solve(TreeNode* root) {
    vector<int> res;
    dfs(root, 0, res);
    return res;
}
