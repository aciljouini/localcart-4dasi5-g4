package tn.esprit.userservice.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.userservice.dto.CreatePostRequest;
import tn.esprit.userservice.dto.FeedResponse;
import tn.esprit.userservice.dto.PostResponse;
import tn.esprit.userservice.dto.SharePostRequest;
import tn.esprit.userservice.entity.Post;
import tn.esprit.userservice.entity.Visibility;
import tn.esprit.userservice.exception.ForbiddenOperationException;
import tn.esprit.userservice.exception.ResourceNotFoundException;
import tn.esprit.userservice.mapper.PostMapper;
import tn.esprit.userservice.repository.FollowRepository;
import tn.esprit.userservice.repository.LikeRepository;
import tn.esprit.userservice.repository.PostRepository;

import java.util.List;

/**
 * Business rules for posts: creation defaults, visibility-checked reads,
 * cursor-paginated personalized feed, share flattening, and author-only deletion.
 * All reads are local (no Keycloak interaction).
 */
@Service
@RequiredArgsConstructor
public class PostService {

    static final int DEFAULT_FEED_SIZE = 20;
    static final int MAX_FEED_SIZE = 50;

    private final PostRepository postRepository;
    private final LikeRepository likeRepository;
    private final FollowRepository followRepository;
    private final VisibilityGuard visibilityGuard;
    private final PostMapper postMapper;

    @Transactional
    public PostResponse create(String authorId, CreatePostRequest req) {
        Post post = Post.builder()
                .authorId(authorId)
                .content(req.content())
                .imageUrl(req.imageUrl())
                .visibility(req.visibility() == null ? Visibility.PUBLIC : req.visibility())
                .originalPostId(null)
                .likesCount(0L)
                .sharesCount(0L)
                .build();
        Post saved = postRepository.save(post);
        return postMapper.toResponse(saved, false);
    }

    @Transactional(readOnly = true)
    public PostResponse getById(String requesterId, Long id) {
        Post post = postRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Post", id));
        visibilityGuard.ensureVisible(post, requesterId);
        boolean likedByMe = likeRepository.existsByPostIdAndUserId(id, requesterId);
        return postMapper.toResponse(post, likedByMe);
    }

    @Transactional(readOnly = true)
    public FeedResponse feed(String viewerId, Long cursor, Integer size) {
        int resolved = (size == null) ? DEFAULT_FEED_SIZE
                : Math.min(Math.max(size, 1), MAX_FEED_SIZE);
        List<String> followedIds = followRepository.findFollowedIds(viewerId);
        List<Post> page = postRepository.findFeedPage(viewerId, followedIds, cursor,
                PageRequest.of(0, resolved + 1));
        boolean hasMore = page.size() > resolved;
        List<Post> pageItems = hasMore ? page.subList(0, resolved) : page;
        Long nextCursor = hasMore && !pageItems.isEmpty()
                ? pageItems.get(pageItems.size() - 1).getId()
                : null;
        List<PostResponse> items = pageItems.stream()
                .map(p -> postMapper.toResponse(p,
                        likeRepository.existsByPostIdAndUserId(p.getId(), viewerId)))
                .toList();
        return new FeedResponse(items, nextCursor);
    }

    @Transactional
    public PostResponse share(String sharerId, Long postId, SharePostRequest req) {
        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new ResourceNotFoundException("Post", postId));
        visibilityGuard.ensureVisible(post, sharerId);
        Long originalId = post.getOriginalPostId() != null ? post.getOriginalPostId() : post.getId();
        Post newPost = postRepository.save(Post.builder()
                .authorId(sharerId)
                .content(req.comment() == null ? "" : req.comment())
                .imageUrl(null)
                .visibility(req.visibility() == null ? Visibility.PUBLIC : req.visibility())
                .originalPostId(originalId)
                .likesCount(0L)
                .sharesCount(0L)
                .build());
        postRepository.incrementSharesCount(originalId);
        return postMapper.toResponse(newPost, false);
    }

    @Transactional
    public void delete(String requesterId, Long postId) {
        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new ResourceNotFoundException("Post", postId));
        if (!post.getAuthorId().equals(requesterId)) {
            throw new ForbiddenOperationException("Only the author can delete a post");
        }
        likeRepository.deleteByPostId(postId);
        postRepository.delete(post);
    }
}
