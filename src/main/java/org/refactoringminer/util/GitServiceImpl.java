package org.refactoringminer.util;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

import org.eclipse.jgit.api.CheckoutCommand;
import org.eclipse.jgit.api.CloneCommand;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.diff.DiffAlgorithm;
import org.eclipse.jgit.diff.DiffEntry;
import org.eclipse.jgit.diff.DiffEntry.ChangeType;
import org.eclipse.jgit.diff.DiffFormatter;
import org.eclipse.jgit.diff.Edit;
import org.eclipse.jgit.diff.Edit.Type;
import org.eclipse.jgit.diff.RenameDetector;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.lib.RepositoryBuilder;
import org.eclipse.jgit.patch.FileHeader;
import org.eclipse.jgit.patch.HunkHeader;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.revwalk.RevWalkUtils;
import org.eclipse.jgit.revwalk.filter.RevFilter;
import org.eclipse.jgit.transport.FetchResult;
import org.eclipse.jgit.transport.TrackingRefUpdate;
import org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider;
import org.eclipse.jgit.treewalk.TreeWalk;
import org.eclipse.jgit.util.io.DisabledOutputStream;
import org.refactoringminer.api.Churn;
import org.refactoringminer.api.GitService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class GitServiceImpl implements GitService {

	private static final String REMOTE_REFS_PREFIX = "refs/remotes/origin/";
	Logger logger = LoggerFactory.getLogger(GitServiceImpl.class);

	DefaultCommitsFilter commitsFilter = new DefaultCommitsFilter();
	
	@Override
	public Repository cloneIfNotExists(String projectPath, String cloneUrl/*, String branch*/) throws Exception {
		return cloneIfNotExists(projectPath, cloneUrl, null, null);
	}

	@Override
	public Repository cloneIfNotExists(String projectPath, String cloneUrl, String username, String token) throws Exception {
		if (username != null && token != null) {
			return cloneIfNotExists(projectPath, cloneUrl, clone -> clone.setCredentialsProvider(new UsernamePasswordCredentialsProvider(username, token)));
		}
		return cloneIfNotExists(projectPath, cloneUrl, clone -> clone);
	}

	@Override
	public Repository cloneIfNotExists(String projectPath, String cloneUrl, Function<CloneCommand, CloneCommand> customSettings) throws Exception {
		Path path = Path.of(projectPath);
		File folder = path.toFile();
		if (folder.exists() && folder.list().length > 0) {
			File index = path.resolve(".git").toFile();
			RepositoryBuilder builder = new RepositoryBuilder();
			return builder
					.setGitDir(index.exists() ? index : folder)
					.readEnvironment()
					.findGitDir()
					.build();
		}
		logger.info("Cloning {} ...", cloneUrl);
		Git git = customSettings.apply(Git.cloneRepository()
						.setDirectory(folder)
						.setURI(cloneUrl)
						.setCloneAllBranches(true))
				.call();
		return git.getRepository();
	}

	@Override
	public Repository openRepository(String repositoryPath) throws Exception {
		File folder = new File(repositoryPath);
		Repository repository;
		if (folder.exists()) {
			String[] contents = folder.list();
			boolean dotGitFound = false;
			for(String content : contents) {
				if(content.equals(".git")) {
					dotGitFound = true;
					break;
				}
			}
			RepositoryBuilder builder = new RepositoryBuilder();
			repository = builder
					.setGitDir(dotGitFound ? new File(folder, ".git") : folder)
					.readEnvironment()
					.findGitDir()
					.build();
		} else {
			throw new FileNotFoundException(repositoryPath);
		}
		return repository;
	}

	public void checkout(Repository repository, String commitId) throws Exception {
	    logger.info("Checking out {} {} ...", repository.getDirectory().getParent().toString(), commitId);
	    try (Git git = new Git(repository)) {
	        CheckoutCommand checkout = git.checkout().setName(commitId);
	        checkout.call();
	    }
//		File workingDir = repository.getDirectory().getParentFile();
//		ExternalProcess.execute(workingDir, "git", "checkout", commitId);
	}

	public void checkout2(Repository repository, String commitId) throws Exception {
	    logger.info("Checking out {} {} ...", repository.getDirectory().getParent().toString(), commitId);
		File workingDir = repository.getDirectory().getParentFile();
		String output = ExternalProcess.execute(workingDir, "git", "checkout", commitId);
		if (output.startsWith("fatal")) {
		    throw new RuntimeException("git error " + output);
		}
	}

	@Override
	public int countCommits(Repository repository, String branch) throws Exception {
		RevWalk walk = new RevWalk(repository);
		try {
			Ref ref = repository.findRef(REMOTE_REFS_PREFIX + branch);
			ObjectId objectId = ref.getObjectId();
			RevCommit start = walk.parseCommit(objectId);
			walk.setRevFilter(RevFilter.NO_MERGES);
			return RevWalkUtils.count(walk, start, null);
		} finally {
			walk.dispose();
		}
	}

	private List<TrackingRefUpdate> fetch(Repository repository) throws Exception {
        logger.info("Fetching changes of repository {}", repository.getDirectory().toString());
        try (Git git = new Git(repository)) {
    		FetchResult result = git.fetch().call();
    		
    		Collection<TrackingRefUpdate> updates = result.getTrackingRefUpdates();
    		List<TrackingRefUpdate> remoteRefsChanges = new ArrayList<TrackingRefUpdate>();
    		for (TrackingRefUpdate update : updates) {
    			String refName = update.getLocalName();
    			if (refName.startsWith(REMOTE_REFS_PREFIX)) {
    				ObjectId newObjectId = update.getNewObjectId();
    				logger.info("{} is now at {}", refName, newObjectId.getName());
    				remoteRefsChanges.add(update);
    			}
    		}
    		if (updates.isEmpty()) {
    			logger.info("Nothing changed");
    		}
    		return remoteRefsChanges;
        }
	}

	public RevWalk fetchAndCreateNewRevsWalk(Repository repository) throws Exception {
		return this.fetchAndCreateNewRevsWalk(repository, null);
	}

	public RevWalk fetchAndCreateNewRevsWalk(Repository repository, String branch) throws Exception {
		List<ObjectId> currentRemoteRefs = new ArrayList<ObjectId>(); 
		for (Ref ref : repository.getRefDatabase().getRefs()) {
			String refName = ref.getName();
			if (refName.startsWith(REMOTE_REFS_PREFIX)) {
				currentRemoteRefs.add(ref.getObjectId());
			}
		}
		
		List<TrackingRefUpdate> newRemoteRefs = this.fetch(repository);
		
		RevWalk walk = new RevWalk(repository);
		for (TrackingRefUpdate newRef : newRemoteRefs) {
			if (branch == null || newRef.getLocalName().endsWith("/" + branch)) {
				walk.markStart(walk.parseCommit(newRef.getNewObjectId()));
			}
		}
		for (ObjectId oldRef : currentRemoteRefs) {
			walk.markUninteresting(walk.parseCommit(oldRef));
		}
		walk.setRevFilter(commitsFilter);
		return walk;
	}

	public RevWalk createAllRevsWalk(Repository repository) throws Exception {
		return this.createAllRevsWalk(repository, null);
	}

	public RevWalk createAllRevsWalk(Repository repository, String branch) throws Exception {
		List<ObjectId> currentRemoteRefs = new ArrayList<ObjectId>(); 
		for (Ref ref : repository.getRefDatabase().getRefs()) {
			String refName = ref.getName();
			if (refName.startsWith(REMOTE_REFS_PREFIX)) {
				if (branch == null || refName.endsWith("/" + branch)) {
					currentRemoteRefs.add(ref.getObjectId());
				}
			}
		}
		
		RevWalk walk = new RevWalk(repository);
		for (ObjectId newRef : currentRemoteRefs) {
			walk.markStart(walk.parseCommit(newRef));
		}
		walk.setRevFilter(commitsFilter);
		return walk;
	}
	
	@Override
	public Iterable<RevCommit> createRevsWalkBetweenTags(Repository repository, String startTag, String endTag)
			throws Exception {
		Ref refFrom = repository.findRef(startTag);
		Ref refTo = repository.findRef(endTag);
		try (Git git = new Git(repository)) {
			List<RevCommit> revCommits = StreamSupport.stream(git.log().addRange(getActualRefObjectId(repository, refFrom), getActualRefObjectId(repository, refTo)).call()
					.spliterator(), false)
			        .filter(r -> r.getParentCount() == 1)
			        .collect(Collectors.toList());
			Collections.reverse(revCommits);
			return revCommits;
		}
	}

	//the commit of an annotated tag, whose ref is peeled only when it is loaded from packed-refs
	private ObjectId getActualRefObjectId(Repository repository, Ref ref) throws IOException {
		Ref peeled = ref.isPeeled() ? ref : repository.getRefDatabase().peel(ref);
		if(peeled.getPeeledObjectId() != null) {
			return peeled.getPeeledObjectId();
		}
		return peeled.getObjectId();
	}

	@Override
	public Iterable<RevCommit> createRevsWalkBetweenCommits(Repository repository, String startCommitId, String endCommitId)
			throws Exception {
		ObjectId from = repository.resolve(startCommitId);
		ObjectId to = repository.resolve(endCommitId);
		try (Git git = new Git(repository)) {
			Iterable<RevCommit> iterable = git.log().add(from).call();
			RevCommit parentOfStartCommit = null;
			for(RevCommit commit : iterable) {
				if(commit.getId().getName().startsWith(startCommitId)) {
					if(commit.getParentCount() >= 1) {
						parentOfStartCommit = commit.getParent(0);
						break;
					}
				}
			}
			ObjectId since = parentOfStartCommit != null ? parentOfStartCommit.getId() : from;
			List<RevCommit> revCommits = StreamSupport.stream(git.log().addRange(since, to).call()
					.spliterator(), false)
					.filter(r -> r.getParentCount() == 1)
			        .collect(Collectors.toList());
			Collections.reverse(revCommits);
			return revCommits;
		}
	}

	public boolean isCommitAnalyzed(String sha1) {
		return false;
	}

	private class DefaultCommitsFilter extends RevFilter {
		@Override
		public final boolean include(final RevWalk walker, final RevCommit c) {
			return c.getParentCount() == 1 && !isCommitAnalyzed(c.getName());
		}

		@Override
		public final RevFilter clone() {
			return this;
		}

		@Override
		public final boolean requiresCommitBody() {
			return false;
		}

		@Override
		public String toString() {
			return "RegularCommitsFilter";
		}
	}

	public void fileTreeDiff(Repository repository, RevCommit currentCommit, Set<String> javaFilesBefore, Set<String> javaFilesCurrent, Map<String, String> renamedFilesHint) throws Exception {
        if (currentCommit.getParentCount() > 0) {
            fileTreeDiff(repository, currentCommit.getParent(0), currentCommit, javaFilesBefore, javaFilesCurrent, renamedFilesHint);
        }
        else if(currentCommit.getParentCount() == 0) {
        	//initial commit of the repository
        	ObjectId newTree = currentCommit.getTree();
        	final TreeWalk tw = new TreeWalk(repository);
        	tw.setRecursive(true);
        	tw.addTree(newTree);
        	
        	while(tw.next()) {
        		String newPath = tw.getPathString();
        		if (isJavafile(newPath)) {
        			javaFilesCurrent.add(newPath);
        		}
        	}
        	tw.close();
        	new LinguistAttributes(repository, currentCommit).removeGeneratedOrVendored(javaFilesCurrent);
        }
	}

	@Override
	public void fileTreeDiff(Repository repository, RevCommit parentCommit, RevCommit currentCommit, Set<String> javaFilesBefore, Set<String> javaFilesCurrent, Map<String, String> renamedFilesHint) throws Exception {
		ObjectId oldTree = parentCommit.getTree();
		ObjectId newTree = currentCommit.getTree();
		final TreeWalk tw = new TreeWalk(repository);
		tw.setRecursive(true);
		tw.addTree(oldTree);
		tw.addTree(newTree);

		final RenameDetector rd = new RenameDetector(repository);
		rd.setRenameScore(55);
		rd.addAll(DiffEntry.scan(tw));

		for (DiffEntry diff : rd.compute(tw.getObjectReader(), null)) {
			ChangeType changeType = diff.getChangeType();
			String oldPath = diff.getOldPath();
			String newPath = diff.getNewPath();
			if (changeType != ChangeType.ADD) {
				if (isJavafile(oldPath)) {
					javaFilesBefore.add(oldPath);
				}
			}
			if (changeType != ChangeType.DELETE) {
				if (isJavafile(newPath)) {
					javaFilesCurrent.add(newPath);
				}
			}
			if (changeType == ChangeType.RENAME && diff.getScore() >= rd.getRenameScore()) {
				if (isJavafile(oldPath) && isJavafile(newPath)) {
					renamedFilesHint.put(oldPath, newPath);
				}
			}
		}
		tw.close();
		//skip the files the repository marks as generated or vendored (issue #1268)
		new LinguistAttributes(repository, parentCommit).removeGeneratedOrVendored(javaFilesBefore);
		new LinguistAttributes(repository, currentCommit).removeGeneratedOrVendored(javaFilesCurrent);
		renamedFilesHint.entrySet().removeIf(e -> !javaFilesBefore.contains(e.getKey()) || !javaFilesCurrent.contains(e.getValue()));
	}

	private boolean isJavafile(String path) {
		return PathFileUtils.isSupportedFile(path);
	}

	@Override
	public Churn churn(Repository repository, RevCommit currentCommit) throws Exception {
		if (currentCommit.getParentCount() > 0) {
        	ObjectId oldTree = currentCommit.getParent(0).getTree();
	        ObjectId newTree = currentCommit.getTree();
        	final TreeWalk tw = new TreeWalk(repository);
        	tw.setRecursive(true);
        	tw.addTree(oldTree);
        	tw.addTree(newTree);
        	
        	List<DiffEntry> diffs = DiffEntry.scan(tw);
        	DiffFormatter diffFormatter = new DiffFormatter(DisabledOutputStream.INSTANCE);
    		diffFormatter.setRepository(repository);
    		diffFormatter.setContext(0);
    		diffFormatter.setDetectRenames(true);
    		diffFormatter.setDiffAlgorithm(DiffAlgorithm.getAlgorithm(DiffAlgorithm.SupportedAlgorithm.MYERS));

    		RenameDetector rd = new RenameDetector(repository);
    		rd.setRenameScore(50);
    		rd.addAll(diffs);
    		diffs = rd.compute();

        	int addedLines = 0;
    		int deletedLines = 0;
        	for (DiffEntry entry : diffs) {
    			FileHeader header = diffFormatter.toFileHeader(entry);
            	List<? extends HunkHeader> hunks = header.getHunks();
            	for (HunkHeader hunkHeader : hunks) {
            		for (Edit edit : hunkHeader.toEditList()) {
    					if (edit.getType() == Type.INSERT) {
    						addedLines += edit.getLengthB();
    					} else if (edit.getType() == Type.DELETE) {
    						deletedLines += edit.getLengthA();
    					} else if (edit.getType() == Type.REPLACE) {
    						deletedLines += edit.getLengthA();
    						addedLines += edit.getLengthB();
    					}
    				}
            	}
        	}
        	diffFormatter.close();
        	return new Churn(addedLines, deletedLines);
		}
		return null;
	}
}
