// try every start node and walk the whole tree from it: O(n^2)
unordered_map<TreeNode*, vector<TreeNode*>> adj;
int best;

void walk(TreeNode* x, TreeNode* came, int s) {
    best = max(best, s);
    for (TreeNode* y : adj[x])
        if (y != came) walk(y, x, s + y->val);
}

int solve(TreeNode* root) {
    adj.clear();
    vector<TreeNode*> nodes{root};
    for (size_t i = 0; i < nodes.size(); i++) {
        TreeNode* x = nodes[i];
        adj[x];
        for (TreeNode* c : {x->left, x->right})
            if (c) { adj[x].push_back(c); adj[c].push_back(x); nodes.push_back(c); }
    }
    best = INT_MIN;
    for (TreeNode* s : nodes) walk(s, nullptr, s->val);
    return best;
}
