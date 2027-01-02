package com.vintly.application.board;

import com.vintly.domain.board.dto.BoardInfo;
import com.vintly.domain.board.entity.Board;
import com.vintly.domain.board.entity.BoardImg;
import com.vintly.domain.board.service.BoardCommentService;
import com.vintly.domain.board.service.BoardImgService;
import com.vintly.domain.board.service.BoardLikeService;
import com.vintly.domain.block.service.MemberBlockService;
import com.vintly.domain.board.service.BoardService;
import com.vintly.domain.img.service.ImgService;
import com.vintly.domain.img.service.ImgTransactionHelper;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.service.MemberService;
import com.vintly.infra.util.SecurityUtil;
import com.vintly.interfaces.board.BoardException;
import com.vintly.interfaces.board.BoardRequest;
import com.vintly.interfaces.board.BoardResponse;
import com.vintly.interfaces.member.MemberException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class BoardFacade {

    private static final int MAX_IMAGE_COUNT = 10;

    private final BoardService boardService;
    private final BoardImgService boardImgService;
    private final BoardCommentService boardCommentService;
    private final BoardLikeService boardLikeService;
    private final ImgService imgService;
    private final MemberService memberService;
    private final MemberBlockService memberBlockService;

    // 게시글 목록 조회 (검색 — 비로그인 시 차단 필터 미적용)
    @Transactional(readOnly = true)
    public Page<BoardResponse.BoardList> getBoardList(String keyword, Pageable pageable) {
        List<Long> blockedIds = SecurityUtil.findCurrentMemberId()
                .map(memberBlockService::findBlockedIds)
                .orElse(List.of());
        return boardService.getBoardList(keyword, pageable, blockedIds)
                .map(BoardResponse.BoardList::from);
    }

    // 게시글 상세 조회 (비로그인 시 liked=false, 차단 필터 미적용)
    @Transactional(rollbackFor = Exception.class)
    public BoardResponse.BoardDetail getBoard(Long boardId) {
        Board board = boardService.findById(boardId)
                .orElseThrow(BoardException.BoardNotFoundException::new);

        boardService.incrementViewCount(boardId);

        List<BoardInfo.BoardImgInfo> imgList = boardImgService.findImgListByBoardId(boardId);
        Long currentMemberId = SecurityUtil.findCurrentMemberId().orElse(null);
        List<Long> blockedIds = currentMemberId != null
                ? memberBlockService.findBlockedIds(currentMemberId)
                : List.of();

        List<BoardInfo.Comment> comments = boardCommentService.findCommentsByBoardId(boardId, blockedIds);

        var likeStatus = boardLikeService.getStatusForMember(boardId, currentMemberId);
        Long authorId = board.getMember() != null ? board.getMember().getMemberId() : null;
        String authorProfileImgPath = authorId != null
                ? memberService.findById(authorId).map(Member::getProfileImgPath).orElse(null)
                : null;

        BoardInfo.BoardDetail detail = new BoardInfo.BoardDetail(
                board.getBoardId(),
                authorId,
                board.getAuthorNickname(),
                authorProfileImgPath,
                board.getTitle(),
                board.getContent(),
                board.getViewCount() + 1,
                likeStatus.likeCount(),
                likeStatus.liked(),
                imgList,
                comments,
                board.getCreatedAt(),
                board.getUpdatedAt()
        );

        return BoardResponse.BoardDetail.from(detail);
    }

    // 게시글 생성
    @Transactional(rollbackFor = Exception.class)
    public void createBoard(BoardRequest.CreateBoard request) {
        String email = SecurityUtil.getCurrentEmail();
        Member member = memberService.findByEmail(email)
                .orElseThrow(MemberException.MemberNotFoundException::new);

        List<MultipartFile> images = filterNonEmpty(request.images());
        if (images.size() > MAX_IMAGE_COUNT) {
            throw new IllegalArgumentException("이미지는 최대 " + MAX_IMAGE_COUNT + "장까지 업로드 가능합니다.");
        }

        Board board = boardService.createBoard(member, request.title(), request.content());

        if (!images.isEmpty()) {
            List<String> imgUrls = imgService.uploadImgList(images, "board");
            ImgTransactionHelper.deleteOnRollback(imgService, imgUrls);
            boardImgService.saveImgList(imgUrls, board);
        }
    }

    // 게시글 수정
    @Transactional(rollbackFor = Exception.class)
    public void updateBoard(Long boardId, BoardRequest.UpdateBoard request) {
        Board board = boardService.findById(boardId)
                .orElseThrow(BoardException.BoardNotFoundException::new);

        String email = SecurityUtil.getCurrentEmail();
        Member member = memberService.findByEmail(email)
                .orElseThrow(MemberException.MemberNotFoundException::new);

        if (board.getMember() == null || !board.getMember().getMemberId().equals(member.getMemberId())) {
            throw new BoardException.BoardForbiddenException();
        }

        boardService.updateBoard(board, request.title(), request.content());
        updateBoardImg(board, request);
    }

    // 게시글 삭제 (작성자)
    @Transactional(rollbackFor = Exception.class)
    public void deleteBoard(Long boardId) {
        Board board = boardService.findById(boardId)
                .orElseThrow(BoardException.BoardNotFoundException::new);

        String email = SecurityUtil.getCurrentEmail();
        Member member = memberService.findByEmail(email)
                .orElseThrow(MemberException.MemberNotFoundException::new);

        // 소유권 검증을 최상단에서 수행해 권한 없는 요청이 댓글·좋아요·이미지를 건드리지 않도록 차단한다.
        if (board.getMember() == null || !board.getMember().getMemberId().equals(member.getMemberId())) {
            throw new BoardException.BoardForbiddenException();
        }

        List<String> deleteImgPaths = deleteBoardAssociations(board);
        boardService.deleteByWriter(board, member);
        ImgTransactionHelper.deleteAfterCommit(imgService, deleteImgPaths);
    }

    // 게시글 삭제 (관리자)
    @Transactional(rollbackFor = Exception.class)
    public void deleteBoardByAdmin(Long boardId) {
        Board board = boardService.findById(boardId)
                .orElseThrow(BoardException.BoardNotFoundException::new);

        List<String> deleteImgPaths = deleteBoardAssociations(board);
        boardService.deleteByAdmin(board);
        ImgTransactionHelper.deleteAfterCommit(imgService, deleteImgPaths);
    }

    private List<String> deleteBoardAssociations(Board board) {
        List<BoardImg> existingImgList = boardImgService.findImgEntityListByBoardId(board.getBoardId());
        List<String> deleteImgPaths = existingImgList.stream()
                .map(BoardImg::getImgPath)
                .toList();

        if (!existingImgList.isEmpty()) {
            boardImgService.deleteAll(existingImgList);
        }
        boardLikeService.deleteAllLikesByBoard(board);
        boardCommentService.deleteAllByBoardId(board.getBoardId());
        return deleteImgPaths;
    }

    private void updateBoardImg(Board board, BoardRequest.UpdateBoard request) {
        List<Long> remainImgIdList = Optional.ofNullable(request.remainImgIdList())
                .orElse(Collections.emptyList());
        List<MultipartFile> newImages = filterNonEmpty(request.imgList());

        List<BoardImg> existingImgList = boardImgService.findImgEntityListByBoardId(board.getBoardId());

        List<BoardImg> remainingImgs = existingImgList.stream()
                .filter(img -> remainImgIdList.contains(img.getBoardImgId()))
                .toList();

        if (remainingImgs.size() + newImages.size() > MAX_IMAGE_COUNT) {
            throw new IllegalArgumentException("이미지는 최대 " + MAX_IMAGE_COUNT + "장까지 업로드 가능합니다.");
        }

        List<BoardImg> toDelete = existingImgList.stream()
                .filter(img -> !remainImgIdList.contains(img.getBoardImgId()))
                .toList();

        List<String> deleteImgPaths = toDelete.stream()
                .map(BoardImg::getImgPath)
                .toList();

        if (!toDelete.isEmpty()) {
            boardImgService.deleteAll(toDelete);
        }

        // 남은 이미지의 sortOrder를 1부터 재정렬해 1번 삭제 시 다음 이미지가 썸네일로 승격되도록 한다.
        for (int i = 0; i < remainingImgs.size(); i++) {
            remainingImgs.get(i).updateSortOrder(i + 1);
        }

        if (!newImages.isEmpty()) {
            List<String> uploadedPaths = imgService.uploadImgList(newImages, "board");
            ImgTransactionHelper.deleteOnRollback(imgService, uploadedPaths);
            boardImgService.saveImgList(uploadedPaths, board, remainingImgs.size() + 1);
        }

        if (!toDelete.isEmpty() || !newImages.isEmpty()) {
            board.touchUpdatedAt();
        }

        ImgTransactionHelper.deleteAfterCommit(imgService, deleteImgPaths);
    }

    private List<MultipartFile> filterNonEmpty(List<MultipartFile> files) {
        if (CollectionUtils.isEmpty(files)) {
            return List.of();
        }
        return files.stream()
                .filter(file -> file != null && !file.isEmpty())
                .toList();
    }
}
